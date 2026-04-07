package com.monpetitatelier.service;

import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Service d'envoi de SMS via Twilio.
 * Toutes les erreurs sont catchées et logguées silencieusement —
 * un SMS qui ne part pas ne doit jamais faire planter l'application.
 */
@Service
@Slf4j
public class SmsService {

    @Value("${app.sms.enabled:false}")
    private boolean smsEnabled;

    @Value("${app.sms.twilio.account-sid:}")
    private String accountSid;

    @Value("${app.sms.twilio.auth-token:}")
    private String authToken;

    @Value("${app.sms.twilio.from-number:}")
    private String fromNumber;

    /**
     * Envoie un SMS. Échoue silencieusement si :
     * - les SMS sont désactivés globalement
     * - les credentials Twilio ne sont pas configurés
     * - le numéro du destinataire est absent
     * - Twilio retourne une erreur
     */
    public void sendSms(String toNumber, String message) {
        if (!smsEnabled) {
            return;
        }
        if (accountSid == null || accountSid.isBlank()
                || authToken == null || authToken.isBlank()
                || fromNumber == null || fromNumber.isBlank()) {
            log.warn("SMS non envoyé : credentials Twilio manquants (TWILIO_ACCOUNT_SID / TWILIO_AUTH_TOKEN / TWILIO_FROM_NUMBER)");
            return;
        }
        if (toNumber == null || toNumber.isBlank()) {
            return;
        }

        try {
            Twilio.init(accountSid, authToken);
            Message.creator(
                    new PhoneNumber(toNumber),
                    new PhoneNumber(fromNumber),
                    message
            ).create();
            log.debug("SMS envoyé à {}", toNumber);
        } catch (Exception e) {
            log.warn("Échec envoi SMS à {} : {}", toNumber, e.getMessage());
        }
    }
}
