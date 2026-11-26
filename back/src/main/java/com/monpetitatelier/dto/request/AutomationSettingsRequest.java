package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class AutomationSettingsRequest {
    // RDV
    private boolean appointmentConfirmationEmail = true;
    private boolean appointmentReminderJ1 = true;
    private boolean appointmentReminderH2 = false;
    private boolean appointmentCancellationNotifyGarage = true;
    private boolean appointmentCancellationSuggestSlots = true;
    private boolean bookingAutoConfirm = false;
    // Devis
    private boolean quoteAutoSendOnCreation = false;
    private boolean quoteFollowupJ2 = true;
    // Factures
    private boolean invoiceAutoSendOnCreation = true;
    private boolean invoiceUnpaidReminderJ3 = true;
    private boolean invoiceUnpaidReminderJ7 = true;
    private boolean invoiceUnpaidReminderJ14 = true;
    private boolean invoiceUnpaidReminderJ30 = true;
    // CT
    private boolean motReminderEnabled = true;
    private int motReminderDaysBefore = 30;
    // Entretien périodique
    private boolean maintenanceReminderEnabled = true;
    private boolean healthReminderEnabled = false;
    private int maintenanceReminderDaysBefore = 30;
    // SMS
    private boolean smsEnabled = false;
    private boolean smsReminderJ1 = true;
    private boolean smsConfirmation = true;
    private boolean smsVehicleReady = true;
}
