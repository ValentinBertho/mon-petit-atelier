package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "automation_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutomationSettings extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false, unique = true)
    private Garage garage;

    // ── Rendez-vous ──────────────────────────────────────────────────────────
    @Column(name = "appointment_confirmation_email", nullable = false)
    @Builder.Default
    private boolean appointmentConfirmationEmail = true;

    @Column(name = "appointment_reminder_j1", nullable = false)
    @Builder.Default
    private boolean appointmentReminderJ1 = true;

    @Column(name = "appointment_reminder_h2", nullable = false)
    @Builder.Default
    private boolean appointmentReminderH2 = false; // opt-in : utile uniquement pour RDV matinaux

    @Column(name = "appointment_cancellation_notify_garage", nullable = false)
    @Builder.Default
    private boolean appointmentCancellationNotifyGarage = true;

    @Column(name = "appointment_cancellation_suggest_slots", nullable = false)
    @Builder.Default
    private boolean appointmentCancellationSuggestSlots = true;

    /**
     * Préavis minimal (en heures) pour qu'un client annule lui-même depuis le portail.
     * 0 = annulation possible jusqu'au dernier moment.
     */
    /**
     * Réservation en ligne confirmée d'office (RDV créé en CONFIRMED) au lieu d'attendre que
     * l'atelier la valide. Désactivé par défaut : l'atelier garde la main sur son agenda.
     */
    @Column(name = "booking_auto_confirm", nullable = false)
    @Builder.Default
    private boolean bookingAutoConfirm = false;

    @Column(name = "client_cancellation_notice_hours", nullable = false)
    @Builder.Default
    private int clientCancellationNoticeHours = 24;

    // ── Devis ─────────────────────────────────────────────────────────────────
    @Column(name = "quote_auto_send_on_creation", nullable = false)
    @Builder.Default
    private boolean quoteAutoSendOnCreation = false;

    /** Relance J+2 après envoi + rappels d'expiration J-7 et J-1 */
    @Column(name = "quote_followup_j2", nullable = false)
    @Builder.Default
    private boolean quoteFollowupJ2 = true;
    // quote_followup_j5 supprimé : redondant avec les rappels d'expiration

    // ── Factures ──────────────────────────────────────────────────────────────
    @Column(name = "invoice_auto_send_on_creation", nullable = false)
    @Builder.Default
    private boolean invoiceAutoSendOnCreation = true;

    @Column(name = "invoice_unpaid_reminder_j3", nullable = false)
    @Builder.Default
    private boolean invoiceUnpaidReminderJ3 = true;

    @Column(name = "invoice_unpaid_reminder_j7", nullable = false)
    @Builder.Default
    private boolean invoiceUnpaidReminderJ7 = true;

    @Column(name = "invoice_unpaid_reminder_j14", nullable = false)
    @Builder.Default
    private boolean invoiceUnpaidReminderJ14 = true;

    @Column(name = "invoice_unpaid_reminder_j30", nullable = false)
    @Builder.Default
    private boolean invoiceUnpaidReminderJ30 = true;

    // ── Contrôle technique ────────────────────────────────────────────────────
    @Column(name = "mot_reminder_enabled", nullable = false)
    @Builder.Default
    private boolean motReminderEnabled = true;

    @Column(name = "mot_reminder_days_before", nullable = false)
    @Builder.Default
    private int motReminderDaysBefore = 30;

    // ── Relance entretien périodique ──────────────────────────────────────────
    @Column(name = "maintenance_reminder_enabled", nullable = false)
    @Builder.Default
    private boolean maintenanceReminderEnabled = true;

    /** Relance du client sur les points d'inspection restés à suivre, 60 jours après l'inspection. */
    @Column(name = "health_reminder_enabled", nullable = false)
    @Builder.Default
    private boolean healthReminderEnabled = false;

    @Column(name = "maintenance_reminder_days_before", nullable = false)
    @Builder.Default
    private int maintenanceReminderDaysBefore = 30;

    // ── SMS (Twilio) ──────────────────────────────────────────────────────────
    /** Interrupteur principal SMS — false par défaut (Twilio doit être configuré) */
    @Column(name = "sms_enabled", nullable = false)
    @Builder.Default
    private boolean smsEnabled = false;

    /** Envoie un SMS de rappel la veille du RDV (J-1) */
    @Column(name = "sms_reminder_j1", nullable = false)
    @Builder.Default
    private boolean smsReminderJ1 = true;

    /** Envoie un SMS de confirmation immédiatement après la prise de RDV en ligne */
    @Column(name = "sms_confirmation", nullable = false)
    @Builder.Default
    private boolean smsConfirmation = true;

    /** Envoie un SMS au client lorsque son véhicule est prêt (OR passé à "Terminé") */
    @Column(name = "sms_vehicle_ready", nullable = false)
    @Builder.Default
    private boolean smsVehicleReady = true;
}
