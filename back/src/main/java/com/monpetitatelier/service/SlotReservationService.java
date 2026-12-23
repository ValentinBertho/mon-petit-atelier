package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.HoldSlotRequest;
import com.monpetitatelier.dto.response.HoldSlotResponse;
import com.monpetitatelier.dto.response.HoldStatusResponse;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.SlotReservation;
import com.monpetitatelier.entity.enums.BikeType;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.BookingExpiredException;
import com.monpetitatelier.exception.SlotNotAvailableException;
import com.monpetitatelier.repository.SlotReservationRepository;
import com.monpetitatelier.util.LogMask;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SlotReservationService {

    private static final int OTP_EXPIRY_MINUTES = 10;
    private static final int MAX_ATTEMPTS = 5;
    /** Une réservation expirée se rattrape encore pendant une heure, si le créneau est resté libre. */
    private static final int ABANDONED_AFTER_HOURS = 1;
    private static final int CONFIRMED_KEPT_HOURS = 24;

    private final SlotReservationRepository slotReservationRepository;
    private final AppointmentService appointmentService;
    private final GarageManagementService garageManagementService;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    /**
     * Hold a slot for a given garage and return a session token.
     * Sends an OTP code to the provided email.
     */
    @Transactional
    public HoldSlotResponse holdSlot(Garage garage, HoldSlotRequest request) {
        // Le client qui revient changer d'heure ou d'adresse ne doit pas être bloqué par sa propre attente.
        release(garage.getId(), request.getPreviousSessionToken());

        GarageService service = garageManagementService.getBookableService(request.getServiceId(), garage.getId());
        LocalDateTime startTime = request.getStartTime();
        if (!appointmentService.isSlotOffered(garage.getId(), startTime, service.getId())) {
            throw new SlotNotAvailableException("Ce créneau n'est plus disponible. Choisissez-en un autre.");
        }

        String otpCode = generateOtp();
        SlotReservation reservation = slotReservationRepository.save(SlotReservation.builder()
                .garageId(garage.getId())
                .serviceId(service.getId())
                .startTime(startTime)
                .endTime(startTime.plusMinutes(service.getDurationMinutes()))
                .sessionToken(UUID.randomUUID().toString())
                .email(request.getEmail().trim())
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName().trim())
                .phone(request.getPhone())
                .registrationNumber(request.getRegistrationNumber())
                .vehicleBrand(request.getVehicleBrand())
                .vehicleModel(request.getVehicleModel())
                .serialNumber(request.getSerialNumber())
                .bikeType(BikeType.parse(request.getBikeType()))
                .clientNotes(request.getClientNotes())
                .verificationCodeHash(passwordEncoder.encode(otpCode))
                .expiresAt(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES))
                .build());

        sendCode(garage, reservation, otpCode);
        log.info("Slot held for {}", LogMask.email(reservation.getEmail()));
        return toResponse(reservation);
    }

    /**
     * Vérifie le code reçu par e-mail. L'appelant crée ensuite le rendez-vous, s'il n'existe pas déjà.
     *
     * <p>Une erreur ne doit pas annuler la transaction : le nombre d'essais était remis à zéro avec elle,
     * et l'on pouvait essayer autant de codes que l'on voulait.
     */
    @Transactional(noRollbackFor = {BadRequestException.class, BookingExpiredException.class,
            SlotNotAvailableException.class})
    public SlotReservation verify(UUID garageId, String sessionToken, String otpCode) {
        SlotReservation reservation = find(garageId, sessionToken);
        if (reservation.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BookingExpiredException("Ce code a expiré. Demandez-en un nouveau.");
        }
        if (reservation.getAttempts() < MAX_ATTEMPTS
                && passwordEncoder.matches(otpCode, reservation.getVerificationCodeHash())) {
            if (reservation.getAppointmentId() == null && !appointmentService.isStillFreeFor(reservation)) {
                throw new SlotNotAvailableException("Ce créneau vient d'être pris. Choisissez-en un autre.");
            }
            return reservation;
        }
        reservation.setAttempts(Math.min(reservation.getAttempts() + 1, MAX_ATTEMPTS));
        int remaining = MAX_ATTEMPTS - reservation.getAttempts();
        if (remaining == 0) {
            throw new BookingExpiredException("Trop de codes incorrects. Demandez un nouveau code.");
        }
        throw new BadRequestException("Code incorrect. Il vous reste " + remaining
                + (remaining > 1 ? " essais." : " essai."));
    }

    /** Envoie un nouveau code. Une réservation expirée repart pour dix minutes si le créneau est resté libre. */
    @Transactional
    public HoldSlotResponse resendOtp(Garage garage, String sessionToken) {
        SlotReservation reservation = find(garage.getId(), sessionToken);
        if (reservation.getAppointmentId() == null && reservation.getExpiresAt().isBefore(LocalDateTime.now())
                && !appointmentService.canBeRenewed(reservation)) {
            throw new SlotNotAvailableException("Ce créneau vient d'être pris. Choisissez-en un autre.");
        }

        String otpCode = generateOtp();
        reservation.setVerificationCodeHash(passwordEncoder.encode(otpCode));
        reservation.setAttempts(0);
        reservation.setExpiresAt(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
        sendCode(garage, reservation, otpCode);
        return toResponse(reservation);
    }

    /** Ce que la page du code affiche quand elle s'ouvre depuis l'e-mail, sur un autre appareil. */
    @Transactional(readOnly = true)
    public HoldStatusResponse getStatus(UUID garageId, String sessionToken) {
        SlotReservation reservation = slotReservationRepository.findBySessionToken(sessionToken)
                .filter(found -> found.getGarageId().equals(garageId))
                .orElseThrow(SlotReservationService::gone);
        GarageService service = garageManagementService.getServiceById(reservation.getServiceId(), garageId);
        return new HoldStatusResponse(service.getId(), service.getName(), reservation.getStartTime(),
                reservation.getEndTime(), maskEmail(reservation.getEmail()), secondsLeft(reservation));
    }

    /** Rend le créneau : le client est revenu en arrière pour en choisir un autre. */
    @Transactional
    public void release(UUID garageId, String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) return;
        slotReservationRepository.findForUpdate(sessionToken)
                .filter(reservation -> reservation.getGarageId().equals(garageId) && !reservation.isConfirmed())
                .ifPresent(slotReservationRepository::delete);
    }

    /** Cleanup job: abandoned reservations, and those that became an appointment. */
    @Transactional
    public int cleanExpiredReservations() {
        LocalDateTime now = LocalDateTime.now();
        int deleted = slotReservationRepository.deleteFinished(
                now.minusHours(ABANDONED_AFTER_HOURS), now.minusHours(CONFIRMED_KEPT_HOURS));
        if (deleted > 0) {
            log.info("Cleaned up {} expired slot reservations", deleted);
        }
        return deleted;
    }

    /** Réservation de cet atelier, verrouillée. Une réservation confirmée sans rendez-vous date d'avant ce suivi. */
    private SlotReservation find(UUID garageId, String sessionToken) {
        return slotReservationRepository.findForUpdate(sessionToken)
                .filter(reservation -> reservation.getGarageId().equals(garageId))
                .filter(reservation -> !reservation.isConfirmed() || reservation.getAppointmentId() != null)
                .orElseThrow(SlotReservationService::gone);
    }

    private static BookingExpiredException gone() {
        return new BookingExpiredException("Cette réservation n'est plus en attente. Choisissez de nouveau votre créneau.");
    }

    private void sendCode(Garage garage, SlotReservation reservation, String otpCode) {
        try {
            emailService.sendOtpEmail(reservation.getEmail(), reservation.getFirstName(), otpCode, garage,
                    reservation.getStartTime(), reservation.getSessionToken());
        } catch (Exception e) {
            log.error("Failed to send OTP email to {}", LogMask.email(reservation.getEmail()), e);
            // Don't fail the hold — user can request resend
        }
    }

    private static HoldSlotResponse toResponse(SlotReservation reservation) {
        return HoldSlotResponse.builder()
                .sessionToken(reservation.getSessionToken())
                .expiresAt(reservation.getExpiresAt().atZone(ZoneId.systemDefault()).toInstant())
                .expiresInSeconds(secondsLeft(reservation))
                .email(maskEmail(reservation.getEmail()))
                .build();
    }

    private static long secondsLeft(SlotReservation reservation) {
        return Math.max(0, Duration.between(LocalDateTime.now(), reservation.getExpiresAt()).toSeconds());
    }

    private String generateOtp() {
        SecureRandom random = new SecureRandom();
        int code = 100_000 + random.nextInt(900_000);
        return String.valueOf(code);
    }

    private static String maskEmail(String email) {
        int atIdx = email.indexOf('@');
        if (atIdx <= 2) return email;
        return email.charAt(0) + "***" + email.substring(atIdx - 1);
    }
}
