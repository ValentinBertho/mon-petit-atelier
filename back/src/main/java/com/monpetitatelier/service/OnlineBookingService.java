package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.SlotReservation;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.entity.enums.VehicleType;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.exception.SlotNotAvailableException;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.SlotReservationRepository;
import com.monpetitatelier.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Rendez-vous pris par le client lui-même, depuis la page du garage ou depuis son espace.
 *
 * <p>Volontairement hors transaction : la fiche et le véhicule sont enregistrés d'abord, puis le
 * rendez-vous dans sa propre transaction SERIALIZABLE (voir {@link BookingRetryService}).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OnlineBookingService {

    private final SlotReservationService slotReservationService;
    private final BookingRetryService bookingRetryService;
    private final AppointmentService appointmentService;
    private final GarageManagementService garageManagementService;
    private final GarageModuleService garageModuleService;
    private final AutomationSettingsService automationSettingsService;
    private final ClientService clientService;
    private final VehicleService vehicleService;
    private final AuthService authService;
    private final NotificationTriggerService notificationTriggerService;
    private final MagicLinkService magicLinkService;
    private final EmailService emailService;
    private final SmsService smsService;
    private final ClientRepository clientRepository;
    private final VehicleRepository vehicleRepository;
    private final AppointmentRepository appointmentRepository;
    private final SlotReservationRepository slotReservationRepository;
    private final TransactionTemplate transactionTemplate;

    /** Qui vient, et avec quoi. */
    public record Booker(Client client, BookedVehicle vehicle) {}

    /**
     * Véhicule du rendez-vous. {@code declaredLabel} est rempli quand il est sur la fiche d'un autre
     * client : celui qui réserve ne doit revoir que ce qu'il a tapé.
     */
    public record BookedVehicle(Vehicle vehicle, String declaredLabel) {
        static final BookedVehicle NONE = new BookedVehicle(null, null);
    }

    /** Atelier chez qui l'on peut réserver en ligne : actif, avec le module Agenda, et qui n'est pas un essai. */
    public void requireBookable(Garage garage) {
        if (!garage.isActive()) {
            throw new ResourceNotFoundException("Garage", "slug", garage.getSlug());
        }
        garageModuleService.requireModule(garage.getId(), GarageModule.BOOKING);
        // Atelier d'essai : la réservation envoie un code par e-mail à l'adresse saisie, ce qui en
        // ferait un relais d'e-mails vers n'importe qui.
        if (garage.isDemo()) {
            throw new BadRequestException("La réservation en ligne est désactivée sur un atelier d'essai.");
        }
    }

    /**
     * Le client a saisi le code reçu par e-mail : sa fiche, son véhicule, puis le rendez-vous. Rien n'est
     * perdu si une étape échoue, le même code peut être renvoyé.
     */
    public Appointment confirm(Garage garage, String sessionToken, String otpCode) {
        SlotReservation reservation = slotReservationService.verify(garage.getId(), sessionToken, otpCode);
        if (reservation.getAppointmentId() != null) {
            return appointmentRepository.findWithDetails(reservation.getAppointmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", reservation.getAppointmentId()));
        }
        // Pas getBookableService : une prestation retirée des tarifs pendant l'attente reste due à qui l'a choisie.
        GarageService service = garageManagementService.getServiceById(reservation.getServiceId(), garage.getId());
        Booker booker = transactionTemplate.execute(status -> identify(garage, sessionToken));
        AppointmentStatus initialStatus = initialStatus(garage);

        AppointmentService.OnlineBooking booking = bookingRetryService.createFromReservation(garage.getId(), sessionToken,
                () -> newAppointment(garage, service, booker, initialStatus, reservation.getClientNotes())
                        .startTime(reservation.getStartTime())
                        .endTime(reservation.getEndTime())
                        .build());
        if (booking.created()) {
            announce(booking.appointment());
        }
        return booking.appointment();
    }

    /** Réservation d'un client déjà connecté à son espace : pas de code à saisir. */
    public Appointment book(Garage garage, UUID serviceId, LocalDateTime startTime, String clientNotes,
                            Supplier<Booker> identification) {
        requireBookable(garage);
        GarageService service = garageManagementService.getBookableService(serviceId, garage.getId());
        if (!appointmentService.isSlotOffered(garage.getId(), startTime, service.getId())) {
            throw new SlotNotAvailableException("Ce créneau n'est plus disponible. Choisissez-en un autre.");
        }
        Booker booker = transactionTemplate.execute(status -> identification.get());
        AppointmentStatus initialStatus = initialStatus(garage);

        Appointment saved = bookingRetryService.createWithRetry(garage.getId(),
                () -> newAppointment(garage, service, booker, initialStatus, clientNotes)
                        .startTime(startTime)
                        .endTime(startTime.plusMinutes(service.getDurationMinutes()))
                        .build());
        announce(saved);
        return saved;
    }

    /**
     * Véhicule que le client vient de décrire. Déjà au garage : c'est lui, même s'il est sur la fiche de
     * quelqu'un d'autre (client importé sans e-mail, voiture du foyer, véhicule racheté). La fiche ne
     * change pas de propriétaire : c'est au garage de le dire, depuis le rendez-vous.
     */
    public BookedVehicle resolveVehicle(Garage garage, Client client, Vehicle declared) {
        trimToNull(declared);
        boolean identified = declared.isCycle()
                ? declared.getSerialNumber() != null || declared.getBrand() != null || declared.getBikeType() != null
                : declared.getRegistrationNumber() != null;
        if (!identified) {
            return BookedVehicle.NONE;
        }
        Optional<Vehicle> known = vehicleService.findExisting(garage.getId(), declared);
        if (known.isEmpty() && declared.isCycle() && declared.getSerialNumber() == null) {
            // Sans numéro de série, un vélo ne se reconnaît que parmi ceux de ce client.
            known = vehicleService.getVehiclesByClient(client.getId(), garage.getId()).stream()
                    .filter(vehicle -> vehicle.isCycle() && !vehicle.isArchived() && sameDescription(vehicle, declared))
                    .findFirst();
        }
        if (known.isPresent()) {
            boolean own = known.get().getClient().getId().equals(client.getId());
            return new BookedVehicle(known.get(), own ? null : declared.getDisplayLabel());
        }
        declared.setClient(client);
        declared.setGarage(garage);
        return new BookedVehicle(vehicleService.createVehicle(garage.getId(), declared), null);
    }

    private Booker identify(Garage garage, String sessionToken) {
        // Verrou : un double clic attend ici, puis retrouve la fiche et le véhicule du premier envoi.
        SlotReservation reservation = slotReservationRepository.findForUpdate(sessionToken).orElseThrow();

        // createClient renvoie la fiche de cet atelier si l'e-mail y est déjà connu, sinon en crée
        // une, reliée au compte portail existant si la personne est cliente d'un autre atelier.
        Client client = clientService.createClient(garage.getId(), Client.builder()
                .firstName(reservation.getFirstName())
                .lastName(reservation.getLastName())
                .email(reservation.getEmail())
                .phone(reservation.getPhone())
                .build(), false).client();
        if (client.getPhone() == null || client.getPhone().isBlank()) {
            client.setPhone(reservation.getPhone());
        }
        if (client.getConsentDate() == null) {
            client.setConsentDate(LocalDateTime.now());
        }
        client.setUser(authService.findOrCreateUserForClient(client));
        clientRepository.save(client);

        VehicleType type = VehicleService.resolveVehicleType(garage, null);
        return new Booker(client, resolveVehicle(garage, client, Vehicle.builder()
                .vehicleType(type)
                .registrationNumber(reservation.getRegistrationNumber())
                .serialNumber(type == VehicleType.CYCLE ? reservation.getSerialNumber() : null)
                .bikeType(type == VehicleType.CYCLE ? reservation.getBikeType() : null)
                .brand(reservation.getVehicleBrand())
                .model(reservation.getVehicleModel())
                .build()));
    }

    private Appointment.AppointmentBuilder newAppointment(Garage garage, GarageService service, Booker booker,
                                                          AppointmentStatus status, String clientNotes) {
        return Appointment.builder()
                .bookedOnline(true)
                .status(status)
                .clientNotes(clientNotes)
                .garage(garage)
                .client(booker.client())
                .vehicle(booker.vehicle().vehicle())
                .declaredVehicle(booker.vehicle().declaredLabel())
                .service(service);
    }

    private AppointmentStatus initialStatus(Garage garage) {
        return automationSettingsService.getForGarageOrDefault(garage.getId()).isBookingAutoConfirm()
                ? AppointmentStatus.CONFIRMED : AppointmentStatus.PENDING;
    }

    /**
     * Prévient le garage et le client. Un envoi en échec n'annule pas le rendez-vous. Pas d'e-mail de
     * bienvenue séparé : celui de la réservation porte un lien qui ouvre l'espace client sans mot de passe.
     */
    private void announce(Appointment appointment) {
        quietly("notification du garage", () -> notificationTriggerService.notifyGarageNewAppointment(appointment));
        String email = appointment.getClient().getEmail();
        if (email != null && !email.isBlank()) {
            quietly("e-mail au client", () -> emailService.sendBookingEmail(appointment,
                    magicLinkService.createAppointmentAccessLink(appointment)));
        }
        quietly("SMS au client", () -> smsService.sendAppointmentConfirmation(appointment));
    }

    private static void quietly(String what, Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            log.warn("[RDV] Réservation en ligne, échec : {} ({})", what, e.getMessage());
        }
    }

    private static boolean sameDescription(Vehicle known, Vehicle declared) {
        return Objects.equals(known.getBikeType(), declared.getBikeType())
                && ClientLookupService.fold(known.getBrand()).equals(ClientLookupService.fold(declared.getBrand()))
                && ClientLookupService.fold(known.getModel()).equals(ClientLookupService.fold(declared.getModel()));
    }

    private static void trimToNull(Vehicle vehicle) {
        vehicle.setRegistrationNumber(trimToNull(vehicle.getRegistrationNumber()));
        vehicle.setSerialNumber(trimToNull(vehicle.getSerialNumber()));
        vehicle.setBrand(trimToNull(vehicle.getBrand()));
        vehicle.setModel(trimToNull(vehicle.getModel()));
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
