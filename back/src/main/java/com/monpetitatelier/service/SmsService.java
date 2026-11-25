package com.monpetitatelier.service;

import com.monpetitatelier.util.DemoSandbox;
import com.monpetitatelier.util.LogMask;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.AutomationSettings;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.Vehicle;
import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;

/**
 * Service d'envoi de SMS via Twilio.
 *
 * <p>Expose le transport bas-niveau ({@link #sendSms}) ainsi que les trois scénarios
 * métier centralisés (confirmation de RDV, rappel J-1, véhicule prêt). Chaque scénario
 * vérifie l'activation globale + le toggle dédié dans les paramètres d'automatisation du
 * garage et la présence d'un numéro de téléphone client avant d'envoyer.
 *
 * <p>Toutes les erreurs sont catchées et logguées silencieusement —
 * un SMS qui ne part pas ne doit jamais faire planter l'application.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SmsService {

    private final AutomationSettingsService automationSettingsService;
    private final ReminderDedupService reminderDedupService;

    @Value("${app.sms.enabled:false}")
    private boolean smsEnabled;

    @Value("${app.sms.twilio.account-sid:}")
    private String accountSid;

    @Value("${app.sms.twilio.auth-token:}")
    private String authToken;

    @Value("${app.sms.twilio.from-number:}")
    private String fromNumber;

    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    // ── Scénarios métier ──────────────────────────────────────────────────────

    /** SMS de confirmation de RDV (prise en ligne ou confirmation par le garage). */
    public void sendAppointmentConfirmation(Appointment a) {
        if (a == null || a.getGarage() == null || a.getClient() == null || a.getGarage().isDemo()) return;
        // Une réservation en ligne encore à confirmer ne reçoit pas « RDV confirmé » : le SMS part
        // quand l'atelier confirme (et la clé d'idempotence n'est pas consommée avant).
        if (a.getStatus() != com.monpetitatelier.entity.enums.AppointmentStatus.CONFIRMED) return;
        String phone = a.getClient().getPhone();
        if (phone == null || phone.isBlank()) return;

        AutomationSettings s = automationSettingsService.getForGarageOrDefault(a.getGarage().getId());
        if (!s.isSmsEnabled() || !s.isSmsConfirmation()) return;

        // Idempotence : un seul SMS de confirmation par RDV (réservation en ligne OU confirmation back-office).
        if (!reminderDedupService.tryReserve("SMS_CONFIRMATION", "APPOINTMENT", a.getId())) return;

        String date = a.getStartTime() != null ? a.getStartTime().format(DATETIME_FMT) : "";
        String service = a.getService() != null ? a.getService().getName() : "Prestation";
        String garagePhone = a.getGarage().getPhone() != null ? a.getGarage().getPhone() : "";
        String msg = String.format("RDV confirmé le %s chez %s — %s. Contact : %s",
                date, a.getGarage().getName(), service, garagePhone);
        sendSms(phone, msg);
    }

    /** SMS de rappel la veille du RDV (J-1). */
    public void sendAppointmentReminderJ1(Appointment a) {
        if (a == null || a.getGarage() == null || a.getClient() == null || a.getGarage().isDemo()) return;
        String phone = a.getClient().getPhone();
        if (phone == null || phone.isBlank()) return;

        AutomationSettings s = automationSettingsService.getForGarageOrDefault(a.getGarage().getId());
        if (!s.isSmsEnabled() || !s.isSmsReminderJ1()) return;

        String date = a.getStartTime() != null ? a.getStartTime().format(DATETIME_FMT) : "";
        String service = a.getService() != null ? a.getService().getName() : "Prestation";
        String garagePhone = a.getGarage().getPhone() != null ? a.getGarage().getPhone() : "";
        String msg = String.format("Rappel RDV demain %s chez %s — %s. Tél : %s",
                date, a.getGarage().getName(), service, garagePhone);
        sendSms(phone, msg);
    }

    /** SMS "véhicule prêt" lorsqu'un ordre de réparation passe à "Terminé". */
    public void sendVehicleReady(RepairOrder order) {
        if (order == null || order.getGarage() == null || order.getClient() == null
                || order.getGarage().isDemo()) return;
        String phone = order.getClient().getPhone();
        if (phone == null || phone.isBlank()) return;

        AutomationSettings s = automationSettingsService.getForGarageOrDefault(order.getGarage().getId());
        if (!s.isSmsEnabled() || !s.isSmsVehicleReady()) return;

        // Idempotence : un seul SMS "véhicule prêt" par OR.
        if (!reminderDedupService.tryReserve("SMS_VEHICLE_READY", "REPAIR_ORDER", order.getId())) return;

        Vehicle v = order.getVehicle();
        String noun = v != null && v.isCycle() ? "vélo" : "véhicule";
        String label = v == null ? "" : ((v.getBrand() != null ? v.getBrand() + " " : "")
                + (v.getModel() != null ? v.getModel() : "")).trim();
        String garagePhone = order.getGarage().getPhone() != null ? order.getGarage().getPhone() : "";
        String msg = String.format(
                "Votre %s%s est prêt chez %s. Vous pouvez venir le récupérer. Contact : %s",
                noun, label.isBlank() ? "" : " " + label, order.getGarage().getName(), garagePhone);
        sendSms(phone, msg);
    }

    // ── Transport bas-niveau ──────────────────────────────────────────────────

    /**
     * Envoie un SMS. Échoue silencieusement si :
     * - les SMS sont désactivés globalement (côté serveur)
     * - les credentials Twilio ne sont pas configurés
     * - le numéro du destinataire est absent
     * - Twilio retourne une erreur
     */
    public void sendSms(String toNumber, String message) {
        if (DemoSandbox.isActive()) {
            log.info("[SMS] Atelier d'essai — SMS simulé, rien n'est parti");
            return;
        }
        if (!smsEnabled) {
            log.info("[SMS] SMS désactivés (SMS_ENABLED=false) — non envoyé à {}", LogMask.phone(toNumber));
            return;
        }
        if (accountSid == null || accountSid.isBlank()
                || authToken == null || authToken.isBlank()
                || fromNumber == null || fromNumber.isBlank()) {
            log.warn("[SMS] Credentials Twilio manquants (TWILIO_ACCOUNT_SID / TWILIO_AUTH_TOKEN / TWILIO_FROM_NUMBER) — non envoyé à {}", LogMask.phone(toNumber));
            return;
        }
        if (toNumber == null || toNumber.isBlank()) {
            log.warn("[SMS] Numéro destinataire vide — message non envoyé");
            return;
        }

        log.info("[SMS →{}] Envoi en cours…", LogMask.phone(toNumber));
        try {
            Twilio.init(accountSid, authToken);
            Message msg = Message.creator(
                    new PhoneNumber(toNumber),
                    new PhoneNumber(fromNumber),
                    message
            ).create();
            log.info("[SMS] ✓ Envoyé → {} (sid={})", LogMask.phone(toNumber), msg.getSid());
        } catch (Exception e) {
            log.warn("[SMS] ✗ Échec envoi → {}: {}", LogMask.phone(toNumber), e.getMessage());
        }
    }
}
