package com.monpetitatelier.service;

import com.monpetitatelier.entity.AutomationSettings;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.repository.AutomationSettingsRepository;
import com.monpetitatelier.repository.GarageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AutomationSettingsService {

    private final AutomationSettingsRepository settingsRepository;
    private final GarageRepository garageRepository;

    /**
     * Read-only lookup: returns existing settings or a transient default instance
     * (SMS disabled) without writing to the database. Safe to call from a
     * read-only transaction (e.g. notification triggers).
     */
    @Transactional(readOnly = true)
    public AutomationSettings getForGarageOrDefault(UUID garageId) {
        return settingsRepository.findByGarageId(garageId).orElseGet(AutomationSettings::new);
    }

    /**
     * Returns existing settings or creates defaults for the given garage.
     */
    @Transactional
    public AutomationSettings getOrCreateForGarage(UUID garageId) {
        return settingsRepository.findByGarageId(garageId)
                .orElseGet(() -> {
                    Garage garage = garageRepository.findById(garageId)
                            .orElseThrow(() -> new RuntimeException("Garage not found: " + garageId));
                    AutomationSettings defaults = AutomationSettings.builder()
                            .garage(garage)
                            .build();
                    return settingsRepository.save(defaults);
                });
    }

    @Transactional
    public AutomationSettings update(UUID garageId, AutomationSettings patch) {
        AutomationSettings settings = getOrCreateForGarage(garageId);
        settings.setAppointmentConfirmationEmail(patch.isAppointmentConfirmationEmail());
        settings.setAppointmentReminderJ1(patch.isAppointmentReminderJ1());
        settings.setAppointmentReminderH2(patch.isAppointmentReminderH2());
        settings.setAppointmentCancellationNotifyGarage(patch.isAppointmentCancellationNotifyGarage());
        settings.setAppointmentCancellationSuggestSlots(patch.isAppointmentCancellationSuggestSlots());
        settings.setBookingAutoConfirm(patch.isBookingAutoConfirm());
        settings.setQuoteAutoSendOnCreation(patch.isQuoteAutoSendOnCreation());
        settings.setQuoteFollowupJ2(patch.isQuoteFollowupJ2());
        settings.setInvoiceAutoSendOnCreation(patch.isInvoiceAutoSendOnCreation());
        settings.setInvoiceUnpaidReminderJ3(patch.isInvoiceUnpaidReminderJ3());
        settings.setInvoiceUnpaidReminderJ7(patch.isInvoiceUnpaidReminderJ7());
        settings.setInvoiceUnpaidReminderJ14(patch.isInvoiceUnpaidReminderJ14());
        settings.setInvoiceUnpaidReminderJ30(patch.isInvoiceUnpaidReminderJ30());
        settings.setSmsEnabled(patch.isSmsEnabled());
        settings.setSmsReminderJ1(patch.isSmsReminderJ1());
        settings.setSmsConfirmation(patch.isSmsConfirmation());
        settings.setSmsVehicleReady(patch.isSmsVehicleReady());
        settings.setMotReminderEnabled(patch.isMotReminderEnabled());
        settings.setMotReminderDaysBefore(patch.getMotReminderDaysBefore());
        settings.setMaintenanceReminderEnabled(patch.isMaintenanceReminderEnabled());
        settings.setHealthReminderEnabled(patch.isHealthReminderEnabled());
        settings.setMaintenanceReminderDaysBefore(patch.getMaintenanceReminderDaysBefore());
        return settingsRepository.save(settings);
    }
}
