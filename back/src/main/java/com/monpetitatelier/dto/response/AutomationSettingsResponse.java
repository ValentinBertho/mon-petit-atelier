package com.monpetitatelier.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class AutomationSettingsResponse {
    private UUID id;
    // RDV
    private boolean appointmentConfirmationEmail;
    private boolean appointmentReminderJ1;
    private boolean appointmentReminderH2;
    private boolean appointmentCancellationNotifyGarage;
    private boolean appointmentCancellationSuggestSlots;
    private boolean bookingAutoConfirm;
    // Devis
    private boolean quoteAutoSendOnCreation;
    private boolean quoteFollowupJ2;
    // Factures
    private boolean invoiceAutoSendOnCreation;
    private boolean invoiceUnpaidReminderJ3;
    private boolean invoiceUnpaidReminderJ7;
    private boolean invoiceUnpaidReminderJ14;
    private boolean invoiceUnpaidReminderJ30;
    // CT
    private boolean motReminderEnabled;
    private int motReminderDaysBefore;
    // Entretien périodique
    private boolean maintenanceReminderEnabled;
    private boolean healthReminderEnabled;
    private int maintenanceReminderDaysBefore;
    // SMS
    private boolean smsEnabled;
    private boolean smsReminderJ1;
    private boolean smsConfirmation;
    private boolean smsVehicleReady;
}
