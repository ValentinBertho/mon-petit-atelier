package com.monpetitatelier.controller;

import com.monpetitatelier.security.GarageAccessValidator;
import com.monpetitatelier.dto.request.AutomationSettingsRequest;
import com.monpetitatelier.dto.response.AutomationSettingsResponse;
import com.monpetitatelier.entity.AutomationSettings;
import com.monpetitatelier.service.AutomationSettingsService;
import com.monpetitatelier.service.EmailService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/garages/{garageId}/automation-settings")
@RequiredArgsConstructor
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class AutomationSettingsController {

    private final AutomationSettingsService service;
    private final EmailService emailService;

    @GetMapping
    public ResponseEntity<AutomationSettingsResponse> get(@PathVariable UUID garageId) {
        AutomationSettings settings = service.getOrCreateForGarage(garageId);
        return ResponseEntity.ok(toResponse(settings));
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @PutMapping
    @Transactional
    public ResponseEntity<AutomationSettingsResponse> update(@PathVariable UUID garageId,
                                                              @Valid @RequestBody AutomationSettingsRequest request) {
        AutomationSettings patch = AutomationSettings.builder()
                .appointmentConfirmationEmail(request.isAppointmentConfirmationEmail())
                .appointmentReminderJ1(request.isAppointmentReminderJ1())
                .appointmentReminderH2(request.isAppointmentReminderH2())
                .appointmentCancellationNotifyGarage(request.isAppointmentCancellationNotifyGarage())
                .appointmentCancellationSuggestSlots(request.isAppointmentCancellationSuggestSlots())
                .bookingAutoConfirm(request.isBookingAutoConfirm())
                .quoteAutoSendOnCreation(request.isQuoteAutoSendOnCreation())
                .quoteFollowupJ2(request.isQuoteFollowupJ2())
                .invoiceAutoSendOnCreation(request.isInvoiceAutoSendOnCreation())
                .invoiceUnpaidReminderJ3(request.isInvoiceUnpaidReminderJ3())
                .invoiceUnpaidReminderJ7(request.isInvoiceUnpaidReminderJ7())
                .invoiceUnpaidReminderJ14(request.isInvoiceUnpaidReminderJ14())
                .invoiceUnpaidReminderJ30(request.isInvoiceUnpaidReminderJ30())
                .motReminderEnabled(request.isMotReminderEnabled())
                .motReminderDaysBefore(request.getMotReminderDaysBefore())
                .maintenanceReminderEnabled(request.isMaintenanceReminderEnabled())
                .healthReminderEnabled(request.isHealthReminderEnabled())
                .maintenanceReminderDaysBefore(request.getMaintenanceReminderDaysBefore())
                .smsEnabled(request.isSmsEnabled())
                .smsReminderJ1(request.isSmsReminderJ1())
                .smsConfirmation(request.isSmsConfirmation())
                .smsVehicleReady(request.isSmsVehicleReady())
                .build();
        AutomationSettings updated = service.update(garageId, patch);
        return ResponseEntity.ok(toResponse(updated));
    }

    @PostMapping("/test-email")
    // Un @PreAuthorize de méthode remplace celui de la classe : sans le rappel de hasAccess, cette
    // route n'était plus scopée et tout propriétaire d'atelier pouvait la déclencher sur n'importe
    // quel garageId — un relais d'envoi d'e-mails vers une adresse arbitraire.
    @PreAuthorize("hasRole('GARAGE_OWNER') and @garageAccessValidator.hasAccess(authentication, #garageId)")
    public ResponseEntity<Void> sendTestEmail(
            @PathVariable UUID garageId,
            @RequestParam String templateType,
            @RequestParam String recipientEmail) {
        emailService.sendTestEmail(recipientEmail, templateType);
        return ResponseEntity.ok().build();
    }

    private AutomationSettingsResponse toResponse(AutomationSettings s) {
        return AutomationSettingsResponse.builder()
                .id(s.getId())
                .appointmentConfirmationEmail(s.isAppointmentConfirmationEmail())
                .appointmentReminderJ1(s.isAppointmentReminderJ1())
                .appointmentReminderH2(s.isAppointmentReminderH2())
                .appointmentCancellationNotifyGarage(s.isAppointmentCancellationNotifyGarage())
                .appointmentCancellationSuggestSlots(s.isAppointmentCancellationSuggestSlots())
                .bookingAutoConfirm(s.isBookingAutoConfirm())
                .quoteAutoSendOnCreation(s.isQuoteAutoSendOnCreation())
                .quoteFollowupJ2(s.isQuoteFollowupJ2())
                .invoiceAutoSendOnCreation(s.isInvoiceAutoSendOnCreation())
                .invoiceUnpaidReminderJ3(s.isInvoiceUnpaidReminderJ3())
                .invoiceUnpaidReminderJ7(s.isInvoiceUnpaidReminderJ7())
                .invoiceUnpaidReminderJ14(s.isInvoiceUnpaidReminderJ14())
                .invoiceUnpaidReminderJ30(s.isInvoiceUnpaidReminderJ30())
                .motReminderEnabled(s.isMotReminderEnabled())
                .motReminderDaysBefore(s.getMotReminderDaysBefore())
                .maintenanceReminderEnabled(s.isMaintenanceReminderEnabled())
                .healthReminderEnabled(s.isHealthReminderEnabled())
                .maintenanceReminderDaysBefore(s.getMaintenanceReminderDaysBefore())
                .smsEnabled(s.isSmsEnabled())
                .smsReminderJ1(s.isSmsReminderJ1())
                .smsConfirmation(s.isSmsConfirmation())
                .smsVehicleReady(s.isSmsVehicleReady())
                .build();
    }
}
