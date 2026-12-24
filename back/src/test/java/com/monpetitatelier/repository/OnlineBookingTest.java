package com.monpetitatelier.repository;

import com.monpetitatelier.dto.request.HoldSlotRequest;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Availability;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.SlotReservation;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.DayOfWeekFlag;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.BookingExpiredException;
import com.monpetitatelier.exception.SlotNotAvailableException;
import com.monpetitatelier.service.AppointmentService;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.AuthService;
import com.monpetitatelier.service.AutomationSettingsService;
import com.monpetitatelier.service.BookingRetryService;
import com.monpetitatelier.service.ClientService;
import com.monpetitatelier.service.ClosureDayService;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.GarageManagementService;
import com.monpetitatelier.service.GarageModuleService;
import com.monpetitatelier.service.MagicLinkService;
import com.monpetitatelier.service.NotificationTriggerService;
import com.monpetitatelier.service.OnlineBookingService;
import com.monpetitatelier.service.SlotReservationService;
import com.monpetitatelier.service.SmsService;
import com.monpetitatelier.service.VehicleService;
import com.monpetitatelier.util.PublicHoliday;
import com.monpetitatelier.util.WorkshopClock;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Réservation en ligne, du créneau retenu au rendez-vous. Sans transaction autour du test : ce sont les
 * vraies validations en base qui sont vérifiées, dont le nombre d'essais gardé après un code faux.
 */
@JpaSliceTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({OnlineBookingService.class, SlotReservationService.class, BookingRetryService.class, AppointmentService.class,
        ClosureDayService.class, GarageManagementService.class, GarageModuleService.class,
        AutomationSettingsService.class, ClientService.class, VehicleService.class})
class OnlineBookingTest {

    private static final String PLATE = "AB-123-CD";

    @Autowired private OnlineBookingService onlineBookingService;
    @Autowired private SlotReservationService slotReservationService;
    @Autowired private SlotReservationRepository slotReservationRepository;
    @Autowired private AppointmentRepository appointmentRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private ClientRepository clientRepository;
    @Autowired private EntityManager em;
    @Autowired private TransactionTemplate tx;
    @Autowired private JdbcTemplate jdbc;

    @MockBean private PasswordEncoder passwordEncoder;
    @MockBean private AuthService authService;
    @MockBean private AuditLogService auditLogService;
    @MockBean private EmailService emailService;
    @MockBean private SmsService smsService;
    @MockBean private MagicLinkService magicLinkService;
    @MockBean private NotificationTriggerService notificationTriggerService;

    private Garage garage;
    private GarageService service;
    private LocalDateTime start;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "hash:" + inv.getArgument(0));
        when(passwordEncoder.matches(anyString(), anyString()))
                .thenAnswer(inv -> ("hash:" + inv.getArgument(0)).equals(inv.getArgument(1)));
        openWorkshop(GarageType.AUTO);
    }

    @AfterEach
    void tearDown() {
        for (String table : List.of("slot_reservations", "appointments", "vehicles", "client_garages", "clients",
                "availabilities", "garage_services", "garages")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    @Test
    @DisplayName("Cinq codes faux au plus, comptés d'un envoi à l'autre ; un nouveau code repart de zéro")
    void wrongCodesAreCountedAcrossCalls() {
        String token = hold("julie.robin@example.fr", PLATE);
        String code = lastCode();

        for (int i = 1; i <= 4; i++) {
            assertThatThrownBy(() -> confirm(token, "000000")).isInstanceOf(BadRequestException.class);
        }
        assertThat(reservation(token).getAttempts()).isEqualTo(4);
        assertThatThrownBy(() -> confirm(token, "000000")).isInstanceOf(BookingExpiredException.class);
        assertThatThrownBy(() -> confirm(token, code)).isInstanceOf(BookingExpiredException.class);
        assertThat(appointmentRepository.findAll()).isEmpty();

        slotReservationService.resendOtp(garage, token);
        assertThat(confirm(token, lastCode()).getStartTime()).isEqualTo(start);
    }

    @Test
    @DisplayName("Un client du garage sans e-mail sur sa fiche réserve avec sa voiture, sans changer la fiche")
    void aPlateAlreadyOnAnotherRecordIsAccepted() {
        Client imported = tx.execute(status -> {
            Client client = JpaTestFixtures.client(garage, "Camille", "Durand");
            client.setEmail(null);
            client.getGarages().add(garage);
            client = em.merge(client);
            em.persist(JpaTestFixtures.vehicle(garage, client, PLATE));
            return client;
        });

        Appointment booked = confirm(hold("camille.durand@example.fr", "ab 123 cd"), lastCode());

        assertThat(vehicleRepository.findAll()).singleElement()
                .satisfies(car -> assertThat(car.getClient().getId()).isEqualTo(imported.getId()));
        assertThat(booked.getVehicle().getId()).isEqualTo(vehicleRepository.findAll().get(0).getId());
        assertThat(booked.getClient().getId()).isNotEqualTo(imported.getId());
        // La personne revoit ce qu'elle a tapé, pas la fiche de l'autre.
        assertThat(booked.getDeclaredVehicle()).isEqualTo("Peugeot 208 - ab 123 cd");
        assertThat(booked.getClientVehicleLabel()).isEqualTo("Peugeot 208 - ab 123 cd");
    }

    @Test
    @DisplayName("Le même code envoyé deux fois rend le même rendez-vous, et n'écrit qu'une fois au client")
    void theSameCodeTwiceGivesTheSameAppointment() {
        String token = hold("julie.robin@example.fr", PLATE);
        String code = lastCode();

        Appointment first = confirm(token, code);
        Appointment second = confirm(token, code);

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(appointmentRepository.count()).isEqualTo(1);
        assertThat(clientRepository.count()).isEqualTo(1);
        assertThat(vehicleRepository.count()).isEqualTo(1);
        verify(emailService, times(1)).sendBookingEmail(any(), any());
    }

    @Test
    @DisplayName("Un code expiré se renouvelle tant que personne n'a pris le créneau")
    void anExpiredHoldCanBeRenewedWhileTheSlotIsFree() {
        String token = hold("julie.robin@example.fr", PLATE);
        expire(token);
        String oldCode = lastCode();
        assertThatThrownBy(() -> confirm(token, oldCode)).isInstanceOf(BookingExpiredException.class);

        slotReservationService.resendOtp(garage, token);
        expire(token);
        hold("marc.petit@example.fr", "ZZ-999-ZZ");
        assertThatThrownBy(() -> slotReservationService.resendOtp(garage, token))
                .isInstanceOf(SlotNotAvailableException.class);
    }

    @Test
    @DisplayName("Revenir changer d'heure rend le créneau que l'on retenait")
    void changingOnesMindFreesTheSlot() {
        String token = hold("julie.robin@example.fr", PLATE);
        assertThatThrownBy(() -> hold("marc.petit@example.fr", "ZZ-999-ZZ"))
                .isInstanceOf(SlotNotAvailableException.class);

        HoldSlotRequest corrected = request("julie.robin@example.com", PLATE);
        corrected.setPreviousSessionToken(token);
        String second = slotReservationService.holdSlot(garage, corrected).getSessionToken();
        assertThatThrownBy(() -> confirm(token, "000000")).isInstanceOf(BookingExpiredException.class);

        slotReservationService.release(garage.getId(), second);
        assertThat(hold("marc.petit@example.fr", "ZZ-999-ZZ")).isNotBlank();
    }

    @Test
    @DisplayName("Une réservation d'un autre garage reste hors d'atteinte")
    void aHoldBelongsToItsGarage() {
        String token = hold("julie.robin@example.fr", PLATE);
        Garage other = tx.execute(status -> em.merge(JpaTestFixtures.garage("Auto Service Dupont", "auto-service-dupont")));

        assertThatThrownBy(() -> slotReservationService.getStatus(other.getId(), token))
                .isInstanceOf(BookingExpiredException.class);
        slotReservationService.release(other.getId(), token);
        assertThat(slotReservationService.getStatus(garage.getId(), token).email()).isEqualTo("j***n@example.fr");
    }

    @Test
    @DisplayName("Un vélo sans numéro de série n'est pas créé une seconde fois pour le même client")
    void aBikeWithoutSerialNumberIsNotDuplicated() {
        tearDown();
        openWorkshop(GarageType.CYCLE);
        Consumer<HoldSlotRequest> cityBike = request -> {
            request.setRegistrationNumber(null);
            request.setVehicleBrand("Gazelle");
            request.setVehicleModel("Ultimate C8");
            request.setBikeType("CITY");
        };

        Appointment first = book("lea.martin@example.fr", cityBike);
        start = start.plusHours(1);
        Appointment second = book("lea.martin@example.fr", cityBike);

        assertThat(second.getVehicle().getId()).isEqualTo(first.getVehicle().getId());
        assertThat(vehicleRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Fermé les jours fériés, sauf ceux que l'atelier a cochés")
    void closedOnPublicHolidays() {
        LocalDate christmas = PublicHoliday.CHRISTMAS.nextFrom(WorkshopClock.now().toLocalDate().plusDays(1));
        start = christmas.atTime(10, 0);
        assertThatThrownBy(() -> hold("julie.robin@example.fr", PLATE)).isInstanceOf(SlotNotAvailableException.class);

        closureDayService.setHolidayOpen(garage.getId(), PublicHoliday.CHRISTMAS, true);
        assertThat(hold("julie.robin@example.fr", PLATE)).isNotBlank();
        Garage open = tx.execute(status -> em.find(Garage.class, garage.getId()));
        assertThat(closureDayService.closuresBetween(open, christmas, christmas.plusDays(7)))
                .extracting(ClosureDayService.Closure::holiday).containsExactly(PublicHoliday.NEW_YEAR);
    }

    @Autowired private ClosureDayService closureDayService;

    private void openWorkshop(GarageType type) {
        tx.executeWithoutResult(status -> {
            garage = JpaTestFixtures.garage("Garage des Tilleuls", "garage-des-tilleuls");
            garage.setGarageType(type);
            garage = em.merge(garage);
            service = em.merge(GarageService.builder().garage(garage).name("Vidange").durationMinutes(60)
                    .estimatedPrice(new BigDecimal("89.00")).tvaRate(new BigDecimal("20.00"))
                    .active(true).bookable(true).build());
            for (DayOfWeekFlag day : DayOfWeekFlag.values()) {
                em.persist(Availability.builder().garage(garage).dayOfWeek(day).startTime(LocalTime.of(8, 0))
                        .endTime(LocalTime.of(18, 0)).slotDurationMinutes(60).maxConcurrentAppointments(1)
                        .active(true).build());
            }
        });
        // Un jour ouvré à venir qui n'est pas férié.
        LocalDate day = WorkshopClock.now().toLocalDate().plusDays(1);
        while (!PublicHoliday.on(day, null).isEmpty()) day = day.plusDays(1);
        start = day.atTime(10, 0);
    }

    private String hold(String email, String plate) {
        return slotReservationService.holdSlot(garage, request(email, plate)).getSessionToken();
    }

    private Appointment book(String email, Consumer<HoldSlotRequest> changes) {
        HoldSlotRequest request = request(email, null);
        changes.accept(request);
        return confirm(slotReservationService.holdSlot(garage, request).getSessionToken(), lastCode());
    }

    private Appointment confirm(String token, String code) {
        return onlineBookingService.confirm(garage, token, code);
    }

    private HoldSlotRequest request(String email, String plate) {
        HoldSlotRequest request = new HoldSlotRequest();
        request.setStartTime(start);
        request.setServiceId(service.getId());
        request.setEmail(email);
        request.setFirstName("Julie");
        request.setLastName("Robin");
        request.setPhone("06 12 34 56 78");
        request.setRegistrationNumber(plate);
        request.setVehicleBrand("Peugeot");
        request.setVehicleModel("208");
        return request;
    }

    private String lastCode() {
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendOtpEmail(any(), any(), code.capture(), any(), any(), any());
        return code.getValue();
    }

    private SlotReservation reservation(String token) {
        return slotReservationRepository.findBySessionToken(token).orElseThrow();
    }

    private void expire(String token) {
        jdbc.update("UPDATE slot_reservations SET expires_at = ? WHERE session_token = ?",
                LocalDateTime.now().minusMinutes(1), token);
    }
}
