package com.monpetitatelier.service;

import com.monpetitatelier.util.LogMask;
import com.monpetitatelier.dto.request.HoldSlotRequest;
import com.monpetitatelier.dto.response.HoldSlotResponse;
import com.monpetitatelier.entity.SlotReservation;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.SlotNotAvailableException;
import com.monpetitatelier.repository.SlotReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SlotReservationService {

    private static final int OTP_EXPIRY_MINUTES = 10;
    private static final int MAX_ATTEMPTS = 5;
    private static final int OTP_DIGITS = 6;

    private final SlotReservationRepository slotReservationRepository;
    private final AppointmentService appointmentService;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    /**
     * Hold a slot for a given garage and return a session token.
     * Sends an OTP code to the provided email.
     */
    @Transactional
    public HoldSlotResponse holdSlot(UUID garageId, HoldSlotRequest request) {
        LocalDateTime startTime = request.getStartTime();
        LocalDateTime endTime = startTime.plusMinutes(request.getServiceDurationMinutes());

        // Validate slot is still available (appointments + active holds)
        boolean available = appointmentService.isSlotAvailable(garageId, startTime, endTime);
        if (!available) {
            throw new SlotNotAvailableException("Ce créneau n'est plus disponible. Veuillez en choisir un autre.");
        }

        // Generate 6-digit OTP and session token
        String otpCode = generateOtp();
        String sessionToken = UUID.randomUUID().toString();
        String otpHash = passwordEncoder.encode(otpCode);

        SlotReservation reservation = SlotReservation.builder()
                .garageId(garageId)
                .serviceId(request.getServiceId())
                .startTime(startTime)
                .endTime(endTime)
                .sessionToken(sessionToken)
                .email(request.getEmail())
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .phone(request.getPhone())
                .registrationNumber(request.getRegistrationNumber())
                .vehicleBrand(request.getVehicleBrand())
                .vehicleModel(request.getVehicleModel())
                .serialNumber(request.getSerialNumber())
                .bikeType(com.monpetitatelier.entity.enums.BikeType.parse(request.getBikeType()))
                .clientNotes(request.getClientNotes())
                .verificationCodeHash(otpHash)
                .expiresAt(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES))
                .build();

        slotReservationRepository.save(reservation);

        // Send OTP email asynchronously
        try {
            emailService.sendOtpEmail(
                    request.getEmail(),
                    request.getFirstName(),
                    otpCode,
                    request.getGarageName(),
                    startTime
            );
        } catch (Exception e) {
            log.error("Failed to send OTP email to {}", LogMask.email(request.getEmail()), e);
            // Don't fail the hold — user can request resend
        }

        log.info("Slot held for {}", LogMask.email(request.getEmail()));

        return HoldSlotResponse.builder()
                .sessionToken(sessionToken)
                .expiresAt(reservation.getExpiresAt().atZone(ZoneId.systemDefault()).toInstant())
                .email(maskEmail(request.getEmail()))
                .build();
    }

    /**
     * Verify OTP and return the confirmed reservation.
     * Returns the reservation (caller creates the Appointment).
     */
    @Transactional
    public SlotReservation confirmReservation(String sessionToken, String otpCode) {
        SlotReservation reservation = slotReservationRepository.findBySessionToken(sessionToken)
                .orElseThrow(() -> new BadRequestException("Session de réservation introuvable ou expirée."));

        if (reservation.isConfirmed()) {
            throw new BadRequestException("Cette réservation a déjà été confirmée.");
        }

        if (reservation.getExpiresAt().isBefore(LocalDateTime.now())) {
            slotReservationRepository.delete(reservation);
            throw new BadRequestException("Le code a expiré. Veuillez recommencer la réservation.");
        }

        if (reservation.getAttempts() >= MAX_ATTEMPTS) {
            slotReservationRepository.delete(reservation);
            throw new BadRequestException("Trop de tentatives incorrectes. Veuillez recommencer la réservation.");
        }

        if (!passwordEncoder.matches(otpCode, reservation.getVerificationCodeHash())) {
            reservation.setAttempts(reservation.getAttempts() + 1);
            slotReservationRepository.save(reservation);
            int remaining = MAX_ATTEMPTS - reservation.getAttempts();
            throw new BadRequestException("Code incorrect. " + remaining + " tentative(s) restante(s).");
        }

        // OTP verified: re-check slot availability excluding the current session's own hold
        boolean available = appointmentService.isSlotAvailableExcludingSession(
                reservation.getGarageId(), reservation.getStartTime(), reservation.getEndTime(),
                reservation.getSessionToken());

        if (!available) {
            slotReservationRepository.delete(reservation);
            throw new SlotNotAvailableException("Ce créneau vient d'être pris. Veuillez choisir un autre créneau.");
        }

        reservation.setConfirmed(true);
        return slotReservationRepository.save(reservation);
    }

    /**
     * Resend OTP for an existing session.
     */
    @Transactional
    public void resendOtp(String sessionToken, String garageName) {
        SlotReservation reservation = slotReservationRepository.findBySessionToken(sessionToken)
                .orElseThrow(() -> new BadRequestException("Session de réservation introuvable ou expirée."));

        if (reservation.isConfirmed()) {
            throw new BadRequestException("Cette réservation a déjà été confirmée.");
        }

        if (reservation.getExpiresAt().isBefore(LocalDateTime.now())) {
            slotReservationRepository.delete(reservation);
            throw new BadRequestException("La session a expiré. Veuillez recommencer la réservation.");
        }

        // Generate new OTP and extend expiry
        String newOtp = generateOtp();
        reservation.setVerificationCodeHash(passwordEncoder.encode(newOtp));
        reservation.setAttempts(0);
        reservation.setExpiresAt(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
        slotReservationRepository.save(reservation);

        emailService.sendOtpEmail(reservation.getEmail(), reservation.getFirstName(),
                newOtp, garageName, reservation.getStartTime());
    }

    /**
     * Cleanup job: delete all expired, unconfirmed reservations.
     */
    @Transactional
    public int cleanExpiredReservations() {
        int deleted = slotReservationRepository.deleteExpiredReservations(LocalDateTime.now());
        if (deleted > 0) {
            log.info("Cleaned up {} expired slot reservations", deleted);
        }
        return deleted;
    }

    private String generateOtp() {
        SecureRandom random = new SecureRandom();
        int code = 100_000 + random.nextInt(900_000);
        return String.valueOf(code);
    }

    private String maskEmail(String email) {
        int atIdx = email.indexOf('@');
        if (atIdx <= 2) return email;
        return email.charAt(0) + "***" + email.substring(atIdx - 1);
    }
}
