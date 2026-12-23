package com.monpetitatelier.service;

import com.monpetitatelier.util.LogMask;
import com.monpetitatelier.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.monpetitatelier.config.MailProperties;
import com.monpetitatelier.exception.EmailSendException;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.EmailQueue;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.enums.EmailQueueStatus;
import com.monpetitatelier.repository.EmailQueueRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.util.ByteArrayDataSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;
    private final MailProperties mailProperties;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final EmailQueueRepository emailQueueRepository;
    private final DemoSandboxGuard demoSandboxGuard;

    public EmailService(
            @org.springframework.beans.factory.annotation.Autowired(required = false) JavaMailSender mailSender,
            MailProperties mailProperties,
            AppProperties appProperties,
            ObjectMapper objectMapper,
            EmailQueueRepository emailQueueRepository,
            DemoSandboxGuard demoSandboxGuard
    ) {
        this.mailSender = mailSender;
        this.mailProperties = mailProperties;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        this.emailQueueRepository = emailQueueRepository;
        this.demoSandboxGuard = demoSandboxGuard;
    }

    /** Envoi venant d'un atelier d'essai ou vers une adresse qu'il a saisie : rien ne part. */
    private boolean isDemoSandboxEmail(UUID garageId, String to) {
        return demoSandboxGuard != null && demoSandboxGuard.shouldSimulateEmail(garageId, to);
    }

    /**
     * HTML-escape user-controlled values before interpolating them into email templates,
     * to prevent HTML/script injection and content-spoofing/phishing in recipients' inboxes (M1).
     * Apply to free-text / client- or garage-supplied fields (names, vehicle info, motives, messages).
     */
    static String esc(String value) {
        if (value == null) return null;
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    @Async
    public void sendEmail(String to, String subject, String htmlContent) {
        sendEmailWithAttachment(null, to, subject, htmlContent, null, null);
    }

    @Async
    public void sendEmail(UUID garageId, String to, String subject, String htmlContent) {
        sendEmailWithAttachment(garageId, to, subject, htmlContent, null, null);
    }

    @Async
    public void sendEmailWithAttachment(String to, String subject, String htmlContent,
                                        byte[] attachmentBytes, String attachmentFilename) {
        sendEmailWithAttachment(null, to, subject, htmlContent, attachmentBytes, attachmentFilename);
    }

    @Async
    public void sendEmailWithAttachment(UUID garageId, String to, String subject, String htmlContent,
                                        byte[] attachmentBytes, String attachmentFilename) {
        log.info("[EMAIL →{}] \"{}\"", LogMask.email(to), subject);
        // Filet de sécurité : un e-mail transactionnel ne porte pas de lien de désinscription, et
        // le placeholder du gabarit ne doit jamais partir tel quel ni finir dans la file.
        htmlContent = stripUnsubscribePlaceholder(htmlContent);
        EmailQueue queueEntry = createQueueEntry(garageId, to, subject, htmlContent);

        if (isDemoSandboxEmail(garageId, to)) {
            log.info("[EMAIL] Atelier d'essai — envoi simulé, rien n'est parti");
            queueEntry.setErrorMessage("Envoi simulé (atelier d'essai)");
            queueEntry.setStatus(EmailQueueStatus.SENT);
            queueEntry.setSentAt(LocalDateTime.now());
            emailQueueRepository.save(queueEntry);
            return;
        }

        if (!mailProperties.isEnabled()) {
            log.warn("[EMAIL] mail.enabled=false — email non envoyé (mode dev/test)");
            logEmail(to, subject, htmlContent);
            markQueueEntryAsSent(queueEntry);
            return;
        }

        String provider = mailProperties.getProvider() != null ? mailProperties.getProvider().toLowerCase() : "smtp";
        log.info("[EMAIL] provider={}", provider);
        if ("resend".equals(provider)) {
            sendWithResend(to, subject, htmlContent, attachmentBytes, attachmentFilename);
            markQueueEntryAsSent(queueEntry);
            return;
        }

        if (mailSender == null) {
            log.warn("[EMAIL] mailSender null et provider≠resend — email non envoyé");
            logEmail(to, subject, htmlContent);
            markQueueEntryAsSent(queueEntry);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailProperties.getFrom(), mailProperties.getFromName());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            if (attachmentBytes != null && attachmentFilename != null) {
                helper.addAttachment(attachmentFilename, new ByteArrayDataSource(attachmentBytes,
                        attachmentFilename.endsWith(".ics") ? "text/calendar; charset=UTF-8" : "application/pdf"));
            }
            mailSender.send(message);
            markQueueEntryAsSent(queueEntry);
            log.info("✅ Email sent successfully to: {} via SMTP", LogMask.email(to));
        } catch (MessagingException e) {
            markQueueEntryAsFailed(queueEntry, e);
            log.error("❌ Failed to send SMTP email to: {}", LogMask.email(to), e);
            throw new RuntimeException("Failed to send email", e);
        } catch (Exception e) {
            markQueueEntryAsFailed(queueEntry, e);
            log.error("❌ Unexpected error sending SMTP email to: {}", LogMask.email(to), e);
            throw new RuntimeException("Unexpected error sending email", e);
        }
    }

    private EmailQueue createQueueEntry(String to, String subject, String htmlContent) {
        return createQueueEntry(null, to, subject, htmlContent);
    }

    private EmailQueue createQueueEntry(UUID garageId, String to, String subject, String htmlContent) {
        return emailQueueRepository.save(EmailQueue.builder()
                .garageId(garageId)
                .recipient(to)
                .subject(subject)
                .body(htmlContent)
                .status(EmailQueueStatus.PENDING)
                .attempts(0)
                .build());
    }

    private void markQueueEntryAsSent(EmailQueue entry) {
        entry.setStatus(EmailQueueStatus.SENT);
        entry.setAttempts(1);
        entry.setSentAt(LocalDateTime.now());
        entry.setErrorMessage(null);
        emailQueueRepository.save(entry);
    }

    private void markQueueEntryAsFailed(EmailQueue entry, Exception e) {
        entry.setStatus(EmailQueueStatus.FAILED);
        entry.setAttempts(entry.getAttempts() + 1);
        String message = e.getMessage();
        if (message != null && message.length() > 1000) {
            message = message.substring(0, 1000);
        }
        entry.setErrorMessage(message);
        emailQueueRepository.save(entry);
    }

    private void logEmail(String to, String subject, String htmlContent) {
        // The body carries magic links and reset links: written to the logs only where the
        // developer reads them to follow those links (app.mail.log-content, false in prod).
        if (!mailProperties.isLogContent()) {
            log.warn("[EMAIL] Non envoyé → {} \"{}\"", LogMask.email(to), subject);
            return;
        }
        log.info("\n" +
                "════════════════════════════════════════════════════════════════════════\n" +
                "📧 EMAIL (DEV MODE - Not actually sent)\n" +
                "════════════════════════════════════════════════════════════════════════\n" +
                "To: {}\n" +
                "Subject: {}\n" +
                "════════════════════════════════════════════════════════════════════════\n" +
                "Content:\n{}\n" +
                "════════════════════════════════════════════════════════════════════════",
                to, subject, htmlContent);
    }

    private void sendWithResend(String to, String subject, String htmlContent,
                                byte[] attachmentBytes, String attachmentFilename) {
        try {
            if (mailProperties.getResendApiKey() == null || mailProperties.getResendApiKey().isBlank()) {
                log.warn("[EMAIL] RESEND_API_KEY manquant — email non envoyé (mode log seulement)");
                logEmail(to, subject, htmlContent);
                return;
            }

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("from", buildFromAddress());
            payload.put("to", List.of(to));
            payload.put("subject", subject);
            payload.put("html", htmlContent);

            if (attachmentBytes != null && attachmentFilename != null) {
                Map<String, String> attachment = new LinkedHashMap<>();
                attachment.put("filename", attachmentFilename);
                attachment.put("content", Base64.getEncoder().encodeToString(attachmentBytes));
                payload.put("attachments", List.of(attachment));
            }

            log.info("[EMAIL] Appel Resend API → from={} to={}", buildFromAddress(), LogMask.email(to));
            String body = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(mailProperties.getResendBaseUrl() + "/emails"))
                    .header("Authorization", "Bearer " + mailProperties.getResendApiKey())
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                log.info("[EMAIL] ✓ Envoyé via Resend → {} (HTTP {})", LogMask.email(to), status);
                return;
            }

            log.error("[EMAIL] ✗ Resend a refusé l'envoi (HTTP {}) → {}", status, response.body());
            throw new EmailSendException(status, "Resend API error " + status);
        } catch (EmailSendException e) {
            throw e;
        } catch (Exception e) {
            log.error("[EMAIL] ✗ Erreur inattendue lors de l'envoi Resend → {}: {}", LogMask.email(to), e.getMessage(), e);
            throw new EmailSendException(0, "Unexpected error sending Resend email: " + e.getMessage());
        }
    }

    private String buildFromAddress() {
        String from = mailProperties.getFrom() != null ? mailProperties.getFrom().trim() : "";
        String fromName = mailProperties.getFromName() != null ? mailProperties.getFromName().trim() : "";
        if (fromName.isBlank()) {
            return from;
        }
        return fromName + " <" + from + ">";
    }

    public void sendClientWelcomeEmail(String to, String firstName, String garageName, String magicLinkUrl) {
        firstName = esc(firstName); garageName = esc(garageName);
        String subject = "Bienvenue sur votre espace client — " + garageName;
        String htmlContent = buildClientWelcomeEmail(firstName, garageName, magicLinkUrl);
        sendEmail(to, subject, htmlContent);
    }

    private String buildClientWelcomeEmail(String firstName, String garageName, String magicLinkUrl) {
        return """
            <!DOCTYPE html>
            <html lang="fr">
            <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>Bienvenue sur votre espace client</title></head>
            <body style="margin:0;padding:0;background:#f1f5f9;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;">
              <table width="100%%" cellpadding="0" cellspacing="0" style="padding:40px 16px;">
                <tr><td align="center">
                  <table width="600" cellpadding="0" cellspacing="0" style="max-width:600px;width:100%%;">
                    <tr><td style="text-align:center;padding-bottom:32px;">
                      <div style="font-size:24px;font-weight:700;color:#E8531A;">Mon Petit Atelier</div>
                    </td></tr>
                    <tr><td style="background:#fff;border-radius:16px;padding:48px 40px;box-shadow:0 1px 3px rgba(0,0,0,.1);">
                      <h1 style="margin:0 0 8px;font-size:28px;font-weight:700;color:#1e293b;">Bienvenue, %s !</h1>
                      <p style="margin:0 0 24px;font-size:16px;color:#64748b;">
                        <strong>%s</strong> vient de créer votre espace client sur Mon Petit Atelier.
                        Retrouvez-y tous vos rendez-vous, devis, ordres de réparation et factures.
                      </p>
                      <div style="background:#f8fafc;border-radius:12px;padding:24px;margin-bottom:32px;">
                        <p style="margin:0 0 12px;font-size:14px;color:#64748b;font-weight:600;text-transform:uppercase;letter-spacing:.5px;">VOTRE ESPACE CONTIENT</p>
                        <ul style="margin:0;padding-left:20px;color:#475569;font-size:15px;line-height:2;">
                          <li>Vos rendez-vous et leur statut</li>
                          <li>Vos devis et ordres de réparation</li>
                          <li>Vos factures et historique véhicule</li>
                          <li>Vos préférences de communication</li>
                        </ul>
                      </div>
                      <div style="text-align:center;margin-bottom:32px;">
                        <a href="%s" style="display:inline-block;background:#E8531A;color:#fff;text-decoration:none;font-size:16px;font-weight:600;padding:16px 40px;border-radius:10px;">
                          Accéder à mon espace client
                        </a>
                        <p style="margin:16px 0 0;font-size:13px;color:#94a3b8;">
                          Ce lien est valable 48h. Un nouveau lien vous sera envoyé à chaque communication de votre garage.
                        </p>
                      </div>
                      <hr style="border:none;border-top:1px solid #e2e8f0;margin:0 0 24px;">
                      <p style="margin:0;font-size:13px;color:#94a3b8;text-align:center;">
                        Si vous n'avez pas de rendez-vous avec <strong>%s</strong>, vous pouvez ignorer cet email.
                      </p>
                    </td></tr>
                  </table>
                </td></tr>
              </table>
            </body>
            </html>
            """.formatted(firstName, garageName, magicLinkUrl, garageName);
    }

    public void sendFirstConnectionEmail(String to, String firstName, String token) {
        String resetLink = appProperties.getUrl() + "/auth/first-connection?token=" + token;
        String subject = "Bienvenue - Définissez votre mot de passe";
        String htmlContent = buildFirstConnectionEmail(firstName, resetLink);
        sendEmail(to, subject, htmlContent);
    }

    /** Accusé de réception envoyé au garagiste qui vient de remplir le formulaire d'inscription. */
    public void sendWorkshopRequestReceivedEmail(String to, String firstName, String workshopName) {
        firstName = esc(firstName); workshopName = esc(workshopName);
        String subject = "Votre demande d'ouverture d'atelier est bien reçue";
        String htmlContent = getEmailTemplate()
                .replace("{{title}}", "Demande bien reçue")
                .replace("{{preheader}}", "Nous ouvrons votre atelier et revenons vers vous")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Merci ! Votre demande d'ouverture de l'atelier <strong>%s</strong> sur Mon Petit Atelier est bien reçue.</p>
                        <p>Nous la regardons rapidement. Dès que votre atelier est ouvert, vous recevez un second e-mail pour choisir votre mot de passe.</p>
                        <p style="margin-top:16px;font-size:13px;color:#9CA3AF;">Si vous n'êtes pas à l'origine de cette demande, ignorez cet e-mail.</p>
                        """, firstName, workshopName));
        sendEmail(to, subject, htmlContent);
    }

    /** Prévient l'équipe Mon Petit Atelier qu'une demande d'ouverture d'atelier attend une réponse. */
    public void sendWorkshopRequestAdminNotification(String to, String workshopName, String activityLabel,
                                                     String contactName,
                                                     String contactEmail, String phone, String city,
                                                     String message, UUID requestId, String contactFirstName) {
        String subject = "Nouvelle demande d'atelier : " + workshopName;
        String adminLink = appProperties.getUrl() + "/admin/workshop-requests";
        // Répondre depuis la messagerie de l'espace admin, avec l'adresse Mon Petit Atelier.
        String replyLink = requestId == null ? adminLink : appProperties.getUrl() + "/admin/messagerie?demande=" + requestId
                + "&nom=" + java.net.URLEncoder.encode(workshopName == null ? "" : workshopName, StandardCharsets.UTF_8)
                + "&prenom=" + java.net.URLEncoder.encode(contactFirstName == null ? "" : contactFirstName, StandardCharsets.UTF_8)
                + "&email=" + java.net.URLEncoder.encode(contactEmail == null ? "" : contactEmail, StandardCharsets.UTF_8);
        String htmlContent = getEmailTemplate()
                .replace("{{title}}", "Nouvelle demande d'atelier")
                .replace("{{preheader}}", "Un atelier attend votre validation")
                .replace("{{content}}", String.format("""
                        <p>Un atelier demande à ouvrir son compte.</p>
                        <p><strong>Atelier :</strong> %s<br>
                        <strong>Type :</strong> %s<br>
                        <strong>Contact :</strong> %s<br>
                        <strong>E-mail :</strong> %s<br>
                        <strong>Téléphone :</strong> %s<br>
                        <strong>Ville :</strong> %s</p>
                        <p><strong>Message :</strong><br>%s</p>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Répondre depuis la messagerie</a>
                        </div>
                        <p style="text-align:center;font-size:13px;"><a href="%s" target="_blank">Voir les demandes</a></p>
                        """, esc(workshopName), esc(activityLabel), esc(contactName), esc(contactEmail), esc(orDash(phone)),
                        esc(orDash(city)), esc(orDash(message)), esc(replyLink), adminLink));
        sendEmail(to, subject, htmlContent);
    }

    private static String orDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    public void sendPasswordResetEmail(String to, String firstName, String token) {
        String resetLink = appProperties.getUrl() + "/auth/reset-password?token=" + token;
        String subject = "Réinitialisation de votre mot de passe";
        String htmlContent = buildPasswordResetEmail(firstName, resetLink);
        sendEmail(to, subject, htmlContent);
    }

    /**
     * Code de réservation. Le bouton rouvre la page du code, même sur un autre appareil que celui où la
     * réservation a commencé. Le jeton et le code sont après un « # » : ils ne partent vers aucun serveur,
     * et un antivirus qui visite le lien ne confirme rien (le client valide lui-même).
     */
    public void sendOtpEmail(String to, String firstName, String otpCode, Garage garage,
                             java.time.LocalDateTime appointmentTime, String sessionToken) {
        String formattedDate = appointmentTime.format(
                java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy \u00e0 HH:mm"));
        String confirmUrl = appProperties.getUrl() + "/garage/" + garage.getSlug() + "/book/otp#t=" + sessionToken
                + "&c=" + otpCode;
        String subject = "Votre code de confirmation - " + garage.getName();
        String htmlContent = buildOtpEmail(esc(firstName), otpCode, esc(garage.getName()), formattedDate, confirmUrl);
        sendEmail(to, subject, htmlContent);
    }

    public void sendAppointmentConfirmationEmail(UUID garageId, String to, String firstName, String garageName,
                                                  String appointmentDate, String serviceName) {
        String subject = "Confirmation de votre rendez-vous";
        String htmlContent = buildAppointmentConfirmationEmail(firstName, garageName, appointmentDate, serviceName);
        sendEmail(garageId, to, subject, htmlContent);
    }

    /**
     * E-mail de réservation, avec le .ics en pièce jointe. Dit la vérité sur l'état du RDV :
     * « demande reçue » tant que l'atelier ne l'a pas confirmée, « confirmé » ensuite. Porte ce
     * dont le client a besoin le jour venu : adresse, téléphone de l'atelier, prix indicatif.
     */
    public void sendBookingEmail(com.monpetitatelier.entity.Appointment appointment) {
        sendBookingEmail(appointment, appProperties.getUrl() + "/mon-espace/rendez-vous/" + appointment.getId());
    }

    /**
     * @param appointmentUrl lien du bouton « Voir mon rendez-vous » : lien magique quand le client
     *                       n'est pas connecté (réservation publique, confirmation par l'atelier),
     *                       sinon l'adresse de la fiche dans l'espace client.
     */
    public void sendBookingEmail(com.monpetitatelier.entity.Appointment appointment, String appointmentUrl) {
        sendBookingEmail(appointment, appointmentUrl, false);
    }

    /** @param moved vrai quand le client vient de déplacer lui-même son rendez-vous. */
    public void sendBookingEmail(com.monpetitatelier.entity.Appointment appointment, String appointmentUrl, boolean moved) {
        if (appointmentUrl == null) {
            appointmentUrl = appProperties.getUrl() + "/mon-espace/rendez-vous/" + appointment.getId();
        }
        com.monpetitatelier.entity.Client client = appointment.getClient();
        com.monpetitatelier.entity.Garage garage = appointment.getGarage();
        if (client == null || garage == null || client.getEmail() == null || client.getEmail().isBlank()) return;

        boolean confirmed = appointment.getStatus() == com.monpetitatelier.entity.enums.AppointmentStatus.CONFIRMED;
        String serviceName = appointment.getService() != null ? appointment.getService().getName() : "Rendez-vous";
        java.math.BigDecimal price = appointment.getService() != null ? appointment.getService().getEstimatedPrice() : null;
        String date = appointment.getStartTime().format(java.time.format.DateTimeFormatter
                .ofPattern("EEEE d MMMM yyyy 'à' HH'h'mm", java.util.Locale.FRANCE));
        String address = garageAddress(garage);
        String firstName = client.getFirstName() != null ? client.getFirstName() : "";

        StringBuilder rows = new StringBuilder();
        rows.append(infoRow("Atelier", esc(garage.getName())));
        rows.append(infoRow("Date", esc(date)));
        rows.append(infoRow("Prestation", esc(serviceName)));
        if (price != null && price.signum() > 0) {
            rows.append(infoRow("Prix indicatif", String.format(java.util.Locale.FRANCE, "%,.2f €", price)));
        }
        if (address != null) {
            String maps = "https://www.google.com/maps/search/?api=1&query="
                    + java.net.URLEncoder.encode(address, java.nio.charset.StandardCharsets.UTF_8);
            rows.append(infoRow("Adresse", "<a href=\"" + maps + "\" target=\"_blank\">" + esc(address) + "</a>"));
        }
        if (garage.getPhone() != null && !garage.getPhone().isBlank()) {
            rows.append(infoRow("Téléphone", "<a href=\"tel:" + esc(garage.getPhone().replace(" ", "")) + "\">"
                    + esc(garage.getPhone()) + "</a>"));
        }

        String intro;
        String subject;
        if (moved) {
            intro = confirmed
                    ? "<p>Votre rendez-vous est bien <strong>déplacé</strong> et confirmé. L'atelier vous attend au nouveau créneau.</p>"
                    : "<p>Votre rendez-vous est bien <strong>déplacé</strong>. L'atelier doit confirmer le nouveau créneau : "
                      + "vous recevrez un e-mail dès que c'est fait. Le créneau vous est réservé en attendant.</p>";
            subject = "Rendez-vous déplacé - " + garage.getName();
        } else {
            intro = confirmed
                    ? "<p>Votre rendez-vous est <strong>confirmé</strong>. L'atelier vous attend.</p>"
                    : "<p>Votre demande de rendez-vous est bien <strong>reçue</strong>. L'atelier doit encore la "
                      + "confirmer : vous recevrez un e-mail dès que c'est fait. Le créneau vous est réservé en attendant.</p>";
            subject = confirmed
                    ? "Rendez-vous confirmé - " + garage.getName()
                    : "Demande de rendez-vous reçue - " + garage.getName();
        }
        String content = String.format("""
                <p class="greeting">Bonjour %s,</p>
                %s
                <div class="%s">%s</div>
                <p style="font-size:14px;color:#6B7280;">Le fichier joint ajoute le rendez-vous à votre agenda.
                Un empêchement ? Déplacez ou annulez le rendez-vous depuis le bouton ci-dessous, sans mot de passe.</p>
                <div class="btn-wrapper">
                    <a href="%s" class="btn" target="_blank">Voir, déplacer ou annuler</a>
                </div>
                """, esc(firstName), intro, confirmed ? "success-card" : "info-card", rows, appointmentUrl);
        String html = getEmailTemplate()
                .replace("{{title}}", moved ? "Rendez-vous déplacé" : confirmed ? "Rendez-vous confirmé" : "Demande de rendez-vous reçue")
                .replace("{{preheader}}", confirmed ? "Votre rendez-vous est confirmé" : "L'atelier va confirmer votre rendez-vous")
                .replace("{{content}}", content);

        byte[] ics = com.monpetitatelier.util.CalendarInvite.build(appointment.getId(),
                appointment.getStartTime(), appointment.getEndTime(),
                serviceName + " - " + garage.getName(), address,
                confirmed ? "Rendez-vous confirmé." : "Demande en attente de confirmation par l'atelier.");
        sendEmailWithAttachment(garage.getId(), client.getEmail(), subject, html, ics, "rendez-vous.ics");
    }

    private static String infoRow(String label, String valueHtml) {
        return "<div class=\"info-row\"><span class=\"label\">" + label + "</span><span class=\"value\">"
                + valueHtml + "</span></div>";
    }

    private static String garageAddress(com.monpetitatelier.entity.Garage garage) {
        String street = garage.getAddressLine1() != null ? garage.getAddressLine1().trim() : "";
        String town = ((garage.getZipCode() != null ? garage.getZipCode().trim() : "") + " "
                + (garage.getCity() != null ? garage.getCity().trim() : "")).trim();
        String full = (street + (street.isEmpty() || town.isEmpty() ? "" : ", ") + town).trim();
        return full.isEmpty() ? null : full;
    }

    /** Lien d'accès à l'espace client, demandé par le client lui-même (page « Recevoir un lien »). */
    public void sendPortalAccessEmail(String to, String firstName, String accessUrl) {
        String html = getEmailTemplate()
                .replace("{{title}}", "Votre lien d'accès")
                .replace("{{preheader}}", "Ouvrez votre espace client en un clic")
                .replace("{{content}}", String.format("""
                        <p class="greeting">Bonjour %s,</p>
                        <p>Voici votre lien pour ouvrir votre espace client : vos rendez-vous, devis et factures, sans mot de passe.</p>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Ouvrir mon espace</a>
                        </div>
                        <p style="font-size:14px;color:#6B7280;">Ce lien sert une fois et reste valable 24 heures. Vous n'avez rien demandé ? Ignorez cet e-mail.</p>
                        """, esc(firstName != null ? firstName : ""), accessUrl));
        sendEmail(to, "Votre lien d'accès à votre espace client", html);
    }

    /** Rappel de rendez-vous J-1. */
    public void sendAppointmentReminderEmail(UUID garageId, String to, String firstName, String garageName,
                                             String appointmentDate, String serviceName) {
        sendAppointmentReminderEmail(garageId, to, firstName, garageName, appointmentDate, serviceName,
                appProperties.getUrl() + "/mon-espace/rendez-vous", false);
    }

    /**
     * Rappel J-1 : le bouton ouvre la fiche du RDV (lien magique), où le client le déplace ou l'annule.
     * Un RDV que l'atelier n'a pas encore confirmé est dit « demandé », pas « réservé ».
     */
    public void sendAppointmentReminderEmail(UUID garageId, String to, String firstName, String garageName,
                                             String appointmentDate, String serviceName, String appointmentUrl,
                                             boolean pending) {
        String intro = pending
                ? "Petit rappel : vous avez demandé un rendez-vous <strong>demain</strong> chez <strong>%s</strong>. "
                        + "L'atelier ne l'a pas encore confirmé : en cas de doute, appelez-le."
                : "Petit rappel : vous avez un rendez-vous <strong>demain</strong> chez <strong>%s</strong>.";
        String subject = "Rappel : votre rendez-vous demain - " + garageName;
        String htmlContent = getEmailTemplate()
                .replace("{{title}}", "Rappel de rendez-vous")
                .replace("{{preheader}}", "Votre rendez-vous est demain")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>%s</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">Date</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Prestation</span><span class="value">%s</span></div>
                        </div>
                        <p style="color:#6B7280;font-size:14px;">Un empêchement ? Déplacez ou annulez votre rendez-vous en un clic, sans mot de passe : l'atelier pourra proposer ce créneau à un autre client.</p>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Déplacer ou annuler</a>
                        </div>
                        <p>À demain !</p>
                        """, esc(firstName), String.format(intro, esc(garageName)), appointmentDate, esc(serviceName), appointmentUrl));
        sendEmail(garageId, to, subject, htmlContent);
    }

    /** Notification d'émission d'une facture. */
    public void sendInvoiceIssuedEmail(String to, String firstName, String garageName,
                                       String invoiceNumber, String totalTtc, String dueDate) {
        String subject = "Votre facture " + invoiceNumber + " - " + garageName;
        String htmlContent = getEmailTemplate()
                .replace("{{title}}", "Nouvelle facture")
                .replace("{{preheader}}", "Une facture a été émise pour votre compte")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Une nouvelle facture a été émise par <strong>%s</strong>. Vous la retrouverez dans votre espace client.</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">Numéro de facture</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Montant TTC</span><span class="value">%s €</span></div>
                            <div class="info-row"><span class="label">Date d'échéance</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/factures" class="btn" target="_blank">Voir ma facture</a>
                        </div>
                        """, firstName, garageName, invoiceNumber, totalTtc, dueDate, appProperties.getUrl()));
        sendEmail(to, subject, htmlContent);
    }

    /** « vélo » pour un atelier vélo, « véhicule » sinon : le client d'un vélociste n'a pas de « véhicule ». */
    private static String vehicleNoun(boolean bike) {
        return bike ? "vélo" : "véhicule";
    }

    private static String capitalize(String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }

    /** Notification de changement de statut d'ordre de réparation. */
    public void sendRepairOrderStatusChangedEmail(UUID garageId, String to, String firstName, String garageName,
                                                   String orderNumber, String newStatus, boolean bike) {
        String noun = vehicleNoun(bike);
        String statusLabel = switch (newStatus) {
            case "IN_PROGRESS"    -> "En cours";
            case "WAITING_PARTS"  -> "En attente de pièces";
            case "COMPLETED"      -> "Terminé";
            case "CANCELLED"      -> "Annulé";
            default               -> newStatus;
        };
        String subject = "Votre " + noun + " : " + statusLabel + " - " + garageName;
        String htmlContent = getEmailTemplate()
                .replace("{{title}}", "Mise à jour de votre ordre de réparation")
                .replace("{{preheader}}", "Le statut de votre " + noun + " a changé")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Le statut de votre %s en réparation chez <strong>%s</strong> vient d'être mis à jour.</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">Référence OR</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Nouveau statut</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/reparations" class="btn" target="_blank">Suivre mon %s</a>
                        </div>
                        """, firstName, noun, garageName, orderNumber, statusLabel, appProperties.getUrl(), noun));
        sendEmail(garageId, to, subject, htmlContent);
    }

    /** Appointment reminder H-2 with magic cancel link. */
    public void sendAppointmentReminderH2Email(String to, String firstName, String garageName,
                                               String appointmentDate, String serviceName,
                                               String cancelLink, String garagePhone, String unsubscribeLink) {
        String subject = "Rappel : votre rendez-vous dans 2h - " + garageName;
        String phoneBlock = garagePhone != null && !garagePhone.isBlank()
                ? "<p style='text-align:center;font-size:13px;color:#6B7280;'>Besoin d'annuler ? Appelez-nous : <a href='tel:" + garagePhone + "' style='color:#E8531A;'>" + garagePhone + "</a></p>"
                : "";
        String html = getEmailTemplate()
                .replace("{{title}}", "Rendez-vous dans 2 heures")
                .replace("{{preheader}}", "N'oubliez pas votre rendez-vous aujourd'hui")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Votre rendez-vous est dans <strong>2 heures</strong> chez <strong>%s</strong>. On vous attend !</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">Date &amp; heure</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Prestation</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Gérer mon rendez-vous</a>
                        </div>
                        %s
                        """, firstName, garageName, appointmentDate, serviceName,
                        cancelLink != null ? cancelLink : appProperties.getUrl() + "/mon-espace/rendez-vous",
                        phoneBlock))
                .replace("{{unsubscribe}}", renderUnsubscribeFooter(unsubscribeLink));
        sendEmail(to, subject, html);
    }

    /** Confirmation RDV avec lien vers espace client. */
    public void sendAppointmentConfirmationWithMagicLinkEmail(String to, String firstName, String garageName,
                                                               String appointmentDate, String serviceName,
                                                               String viewLink) {
        String subject = "✅ Rendez-vous confirmé - " + garageName;
        String html = getEmailTemplate()
                .replace("{{title}}", "Rendez-vous confirmé !")
                .replace("{{preheader}}", "Votre rendez-vous est bien enregistré")
                .replace("{{content}}", String.format("""
                        <p class="greeting">Bonjour %s !</p>
                        <p>Votre rendez-vous chez <strong>%s</strong> est confirmé. Retrouvez tous les détails ci-dessous.</p>
                        <div class="success-card">
                            <div class="info-row"><span class="label">Garage</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Date &amp; heure</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Prestation</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Voir mon rendez-vous</a>
                        </div>
                        <p style="font-size:13px;color:#9CA3AF;text-align:center;">Pour annuler ou modifier, cliquez sur le bouton ci-dessus.</p>
                        """, firstName, garageName, garageName, appointmentDate, serviceName, viewLink));
        sendEmail(to, subject, html);
    }

    /** Annulation RDV client → notif garage. */
    public void sendAppointmentCancelledByClientEmail(String to, String garageName,
                                                       String clientName, String appointmentDate,
                                                       String serviceName, String reason) {
        // clientName & reason are client-supplied and rendered into the garage's inbox — escape (M1)
        clientName = esc(clientName); reason = esc(reason); serviceName = esc(serviceName);
        String subject = "❌ Annulation RDV - " + clientName;
        String reasonBlock = reason != null && !reason.isBlank()
                ? "<div class='info-row'><span class='label'>Motif</span><span class='value'>" + reason + "</span></div>"
                : "";
        String html = getEmailTemplate()
                .replace("{{title}}", "Rendez-vous annulé")
                .replace("{{preheader}}", "Un client vient d'annuler son rendez-vous")
                .replace("{{content}}", String.format("""
                        <p>Un client vient d'annuler son rendez-vous.</p>
                        <div class="warning-card">
                            <div class="info-row"><span class="label">Client</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Date</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Prestation</span><span class="value">%s</span></div>
                            %s
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s/admin/rendez-vous" class="btn" target="_blank">Voir l'agenda</a>
                        </div>
                        """, clientName, appointmentDate, serviceName, reasonBlock, appProperties.getUrl()));
        sendEmail(to, subject, html);
    }

    /** Envoi d'un devis avec PJ PDF et lien de signature. */
    public void sendQuoteWithPdfEmail(String to, String firstName, String garageName,
                                       String quoteNumber, String totalTtc, String validUntil,
                                       String signLink, String viewLink,
                                       byte[] pdfBytes) {
        String subject = "Votre devis " + quoteNumber + " - " + garageName;
        String html = getEmailTemplate()
                .replace("{{title}}", "Votre devis est prêt")
                .replace("{{preheader}}", "Consultez et signez votre devis en ligne")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p><strong>%s</strong> vous a préparé un devis. Vous pouvez le consulter, le signer ou le refuser directement depuis ce mail.</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">Numéro de devis</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Montant TTC</span><span class="value">%s €</span></div>
                            <div class="info-row"><span class="label">Valable jusqu'au</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Signer le devis</a>
                        </div>
                        <p style="text-align:center;margin-top:8px;"><a href="%s" style="color:#E8531A;font-size:13px;">Consulter sans signer</a></p>
                        <p style="font-size:12px;color:#9CA3AF;text-align:center;margin-top:16px;">Le devis est également joint en pièce jointe de cet email.</p>
                        """, firstName, garageName, quoteNumber, totalTtc, validUntil, signLink, viewLink));
        sendEmailWithAttachment(to, subject, html, pdfBytes, "Devis-" + quoteNumber + ".pdf");
    }

    /** Relance devis J+2 ou J+5. */
    public void sendQuoteFollowupEmail(String to, String firstName, String garageName,
                                        String quoteNumber, String totalTtc, String validUntil,
                                        String signLink, int daysSinceSent, String unsubscribeLink) {
        String subject = daysSinceSent <= 3
                ? "Avez-vous eu le temps de consulter votre devis ? - " + garageName
                : "Rappel : votre devis attend votre réponse - " + garageName;
        String intro = daysSinceSent <= 3
                ? "Avez-vous eu le temps de consulter votre devis ?"
                : "Votre devis attend toujours votre réponse. N'hésitez pas à nous contacter si vous avez des questions !";
        String html = getEmailTemplate()
                .replace("{{title}}", "Votre devis en attente")
                .replace("{{preheader}}", "Une réponse de votre part est attendue")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>%s</p>
                        <div class="warning-card">
                            <div class="info-row"><span class="label">Numéro de devis</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Montant TTC</span><span class="value">%s €</span></div>
                            <div class="info-row"><span class="label">Valable jusqu'au</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Répondre au devis</a>
                        </div>
                        """, firstName, intro, quoteNumber, totalTtc, validUntil, signLink))
                .replace("{{unsubscribe}}", renderUnsubscribeFooter(unsubscribeLink));
        sendEmail(to, subject, html);
    }

    /** Envoi d'une facture avec PJ PDF et lien de consultation. */
    public void sendInvoiceWithPdfEmail(UUID garageId, String to, String firstName, String garageName,
                                         String invoiceNumber, String totalTtc, String dueDate,
                                         String viewLink, byte[] pdfBytes) {
        String subject = "Votre facture " + invoiceNumber + " - " + garageName;
        String html = getEmailTemplate()
                .replace("{{title}}", "Votre facture")
                .replace("{{preheader}}", "Votre facture est disponible")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p><strong>%s</strong> vous a adressé une facture. Retrouvez-la ci-jointe et dans votre espace client.</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">Numéro de facture</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Montant TTC</span><span class="value"><strong>%s €</strong></span></div>
                            <div class="info-row"><span class="label">Échéance</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Voir ma facture</a>
                        </div>
                        <p style="font-size:12px;color:#9CA3AF;text-align:center;margin-top:16px;">La facture est également jointe en pièce jointe de cet email.</p>
                        """, firstName, garageName, invoiceNumber, totalTtc, dueDate, viewLink));
        sendEmailWithAttachment(garageId, to, subject, html, pdfBytes, "Facture-" + invoiceNumber + ".pdf");
    }

    /** Relance facture impayée J+3, J+7, J+14. */
    public void sendInvoiceUnpaidReminderEmail(String to, String firstName, String garageName,
                                                String invoiceNumber, String totalTtc, String dueDate,
                                                String viewLink, int daysSinceSent, String unsubscribeLink) {
        String urgency = daysSinceSent >= 14 ? "urgent" : daysSinceSent >= 7 ? "important" : "";
        String subject = "⚠️ Facture impayée " + invoiceNumber + " - " + garageName;
        String intro = switch (daysSinceSent) {
            case 3  -> "Avez-vous bien reçu votre facture ? Elle reste en attente de règlement.";
            case 7  -> "Votre facture est toujours en attente de règlement. Pourriez-vous régulariser cette situation ?";
            default -> "Malgré nos précédents rappels, votre facture reste impayée. Merci de procéder au règlement dans les meilleurs délais.";
        };
        String html = getEmailTemplate()
                .replace("{{title}}", "Facture en attente de règlement")
                .replace("{{preheader}}", "Votre facture nécessite votre attention")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>%s</p>
                        <div class="warning-card">
                            <div class="info-row"><span class="label">Numéro de facture</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Montant TTC</span><span class="value"><strong>%s €</strong></span></div>
                            <div class="info-row"><span class="label">Échéance</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Voir ma facture</a>
                        </div>
                        <p style="font-size:13px;color:#6B7280;text-align:center;">En cas de règlement déjà effectué, veuillez ignorer ce message.</p>
                        """, firstName, intro, invoiceNumber, totalTtc, dueDate, viewLink))
                .replace("{{unsubscribe}}", renderUnsubscribeFooter(unsubscribeLink));
        sendEmail(to, subject, html);
    }

    /** Rappel contrôle technique. */
    public void sendMotReminderEmail(String to, String firstName, String garageName,
                                      String vehicleInfo, String motDate, String bookingUrl, int daysLeft,
                                      String unsubscribeLink) {
        String subject = "Contrôle technique à venir - " + vehicleInfo;
        String urgencyText = daysLeft <= 7 ? "dans " + daysLeft + " jour(s)" : "le " + motDate;
        String html = getEmailTemplate()
                .replace("{{title}}", "Contrôle technique à prévoir")
                .replace("{{preheader}}", "Le contrôle technique de votre véhicule approche")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Le contrôle technique de votre véhicule arrive à échéance <strong>%s</strong>. Pensez à le planifier !</p>
                        <div class="warning-card">
                            <div class="info-row"><span class="label">Véhicule</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Date limite CT</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Prendre rendez-vous</a>
                        </div>
                        <p style="font-size:13px;color:#6B7280;text-align:center;">%s se fera un plaisir de vous accueillir.</p>
                        """, firstName, urgencyText, vehicleInfo, motDate, bookingUrl, garageName))
                .replace("{{unsubscribe}}", renderUnsubscribeFooter(unsubscribeLink));
        sendEmail(to, subject, html);
    }

    /** Rappel entretien / révision périodique. */
    public void sendMaintenanceReminderEmail(String to, String firstName, String garageName,
                                             String vehicleInfo, String serviceDate, String bookingUrl, int daysLeft,
                                             String unsubscribeLink, boolean bike) {
        String noun = vehicleNoun(bike);
        String subject = "Entretien périodique à prévoir - " + vehicleInfo;
        String urgencyText = daysLeft <= 7 ? "dans " + daysLeft + " jour(s)" : "le " + serviceDate;
        String html = getEmailTemplate()
                .replace("{{title}}", "Rappel d'entretien périodique")
                .replace("{{preheader}}", "L'entretien de votre " + noun + " est à prévoir prochainement")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>L'entretien périodique de votre %s est prévu <strong>%s</strong>. Pensez à planifier votre révision !</p>
                        <div class="warning-card">
                            <div class="info-row"><span class="label">%s</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Date d'entretien prévue</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Prendre rendez-vous</a>
                        </div>
                        <p style="font-size:13px;color:#6B7280;text-align:center;">%s se fera un plaisir de vous accueillir.</p>
                        """, firstName, noun, urgencyText, capitalize(noun), vehicleInfo, serviceDate, bookingUrl, garageName))
                .replace("{{unsubscribe}}", renderUnsubscribeFooter(unsubscribeLink));
        sendEmail(to, subject, html);
    }

    /**
     * Carnet de santé : rappelle au client les points relevés à l'inspection et restés à suivre.
     * Chaque ligne est déjà rédigée (« Plaquettes avant — à surveiller, relevé le 12/03/2026 »).
     */
    public void sendVehicleHealthReminderEmail(UUID garageId, String to, String firstName, String garageName,
                                               String vehicleInfo, java.util.List<String> findings,
                                               String bookingUrl, String unsubscribeLink, boolean bike) {
        String noun = vehicleNoun(bike);
        String rows = findings.stream()
                .map(f -> "<li style=\"margin:4px 0;\">" + esc(f) + "</li>")
                .collect(java.util.stream.Collectors.joining());
        String subject = "Points à surveiller sur votre " + noun + " - " + vehicleInfo;
        String html = getEmailTemplate()
                .replace("{{title}}", "Le suivi de votre " + noun)
                .replace("{{preheader}}", "Des points relevés lors de votre dernier passage restent à traiter")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Lors de son dernier passage chez <strong>%s</strong>, votre %s <strong>%s</strong> présentait des points à surveiller. Ils n'ont pas encore été traités :</p>
                        <div class="warning-card">
                            <ul style="margin:0;padding-left:18px;">%s</ul>
                        </div>
                        <p>Un contrôle rapide permet souvent d'éviter une réparation plus coûteuse.</p>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Prendre rendez-vous</a>
                        </div>
                        """, esc(firstName), esc(garageName), noun, esc(vehicleInfo), rows, bookingUrl))
                .replace("{{unsubscribe}}", renderUnsubscribeFooter(unsubscribeLink));
        sendEmail(garageId, to, subject, html);
    }

    /** Relance devis avant expiration. */
    public void sendQuoteExpirationReminderEmail(UUID garageId, String to, String firstName, String garageName,
                                                  String quoteNumber, String totalTtc, String expiryDate,
                                                  int daysLeft) {
        String subject = "Votre devis expire dans " + daysLeft + " jour(s) - " + garageName;
        String htmlContent = getEmailTemplate()
                .replace("{{title}}", "Votre devis expire bientôt")
                .replace("{{preheader}}", "Acceptez ou refusez votre devis avant qu'il n'expire")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Votre devis émis par <strong>%s</strong> expire dans <strong>%d jour(s)</strong>. Pensez à l'accepter ou le refuser avant la date limite.</p>
                        <div class="warning-card">
                            <div class="info-row"><span class="label">Numéro de devis</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Montant TTC</span><span class="value">%s €</span></div>
                            <div class="info-row"><span class="label">Expire le</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/devis" class="btn" target="_blank">Consulter mon devis</a>
                        </div>
                        """, firstName, garageName, daysLeft, quoteNumber, totalTtc, expiryDate, appProperties.getUrl()));
        sendEmail(garageId, to, subject, htmlContent);
    }

    /** Message ad-hoc du garagiste vers le client (ex: "votre voiture est prête"). */
    public void sendAdHocMessageToClient(String to, String firstName, String garageName,
                                          String orderNumber, String message, boolean bike) {
        firstName = esc(firstName); garageName = esc(garageName); message = esc(message);
        String noun = vehicleNoun(bike);
        String subject = "Message de " + garageName + " concernant votre " + noun;
        String htmlContent = getEmailTemplate()
                .replace("{{title}}", "Message de votre garage")
                .replace("{{preheader}}", "Un message de " + garageName)
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p><strong>%s</strong> vous envoie un message concernant votre %s (référence : <strong>%s</strong>) :</p>
                        <div class="info-card">
                            <p style="font-size:15px;color:#111827;font-style:italic;margin:0;">"%s"</p>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/reparations" class="btn" target="_blank">Suivre mon %s</a>
                        </div>
                        """, firstName, garageName, noun, orderNumber, message, appProperties.getUrl(), noun));
        sendEmail(to, subject, htmlContent);
    }

    /** Email d'envoi du rapport d'inspection au client (avec PDF en pièce jointe). */
    public void sendInspectionReportEmail(String to, String firstName, String garageName,
                                           String orderNumber, String vehicleInfo,
                                           byte[] pdfBytes, boolean bike) {
        firstName = esc(firstName); garageName = esc(garageName); vehicleInfo = esc(vehicleInfo);
        String noun = vehicleNoun(bike);
        String subject = "Rapport d'inspection de votre " + noun + " - " + garageName;
        String htmlContent = getEmailTemplate()
                .replace("{{title}}", "Rapport d'inspection")
                .replace("{{preheader}}", "Rapport d'inspection de votre " + noun + " par " + garageName)
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p><strong>%s</strong> a réalisé un rapport d'inspection complet de votre %s. Vous trouverez le rapport détaillé en pièce jointe de cet email.</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">%s</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Référence OR</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/reparations" class="btn" target="_blank">Consulter mon espace client</a>
                        </div>
                        <p style="font-size:12px;color:#9CA3AF;text-align:center;margin-top:8px;">Le rapport complet est joint en pièce jointe (PDF).</p>
                        """, firstName, garageName, noun, capitalize(noun), vehicleInfo, orderNumber, appProperties.getUrl()));
        sendEmailWithAttachment(to, subject, htmlContent, pdfBytes, "Rapport-inspection-" + orderNumber + ".pdf");
    }

    private String buildFirstConnectionEmail(String firstName, String resetLink) {
        return getEmailTemplate()
                .replace("{{title}}", "Bienvenue chez Mon Petit Atelier")
                .replace("{{preheader}}", "Définissez votre mot de passe pour accéder à votre compte")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Bienvenue chez <strong>Mon Petit Atelier</strong> ! Un compte a été créé pour vous. Pour commencer, veuillez définir votre mot de passe.</p>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Définir mon mot de passe</a>
                        </div>
                        <div class="divider"></div>
                        <div class="link-fallback">
                            Si le bouton ne fonctionne pas, copiez ce lien dans votre navigateur :<br>
                            <a href="%s">%s</a>
                        </div>
                        <p style="margin-top:16px;font-size:13px;color:#9CA3AF;">Ce lien est valable pendant <strong>24 heures</strong>. Si vous n'avez pas demandé ce compte, ignorez cet email.</p>
                        """, firstName, resetLink, resetLink, resetLink));
    }

    private String buildPasswordResetEmail(String firstName, String resetLink) {
        return getEmailTemplate()
                .replace("{{title}}", "Réinitialisation de votre mot de passe")
                .replace("{{preheader}}", "Créez un nouveau mot de passe sécurisé")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Vous avez demandé à réinitialiser votre mot de passe. Cliquez sur le bouton ci-dessous pour en créer un nouveau.</p>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Réinitialiser mon mot de passe</a>
                        </div>
                        <div class="divider"></div>
                        <div class="link-fallback">
                            Si le bouton ne fonctionne pas, copiez ce lien :<br>
                            <a href="%s">%s</a>
                        </div>
                        <p style="margin-top:16px;font-size:13px;color:#9CA3AF;">Ce lien est valable pendant <strong>1 heure</strong>. Si vous n'avez pas fait cette demande, ignorez cet email.</p>
                        """, firstName, resetLink, resetLink, resetLink));
    }

    private String buildAppointmentConfirmationEmail(String firstName, String garageName,
                                                      String appointmentDate, String serviceName) {
        return getEmailTemplate()
                .replace("{{title}}", "Confirmation de votre rendez-vous")
                .replace("{{preheader}}", "Votre rendez-vous est confirmé !")
                .replace("{{content}}", String.format("""
                        <p class="greeting">Bonjour %s !</p>
                        <p>Bonne nouvelle : votre rendez-vous est bien confirmé. Nous vous attendons avec plaisir !</p>
                        <div class="success-card">
                            <div class="info-row"><span class="label">Garage</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Date</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Prestation</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/rendez-vous" class="btn" target="_blank">Voir mon rendez-vous</a>
                        </div>
                        <p style="text-align:center;font-size:14px;color:#9CA3AF;">À bientôt !</p>
                        """, firstName, garageName, appointmentDate, serviceName, appProperties.getUrl()));
    }

    private String buildOtpEmail(String firstName, String otpCode, String garageName, String appointmentDate,
                                 String confirmUrl) {
        return getEmailTemplate()
                .replace("{{title}}", "Code de confirmation")
                .replace("{{preheader}}", "Votre code pour confirmer votre rendez-vous")
                .replace("{{content}}", String.format("""
                        <p>Bonjour %s,</p>
                        <p>Vous avez demand\u00e9 \u00e0 r\u00e9server un rendez-vous chez <strong>%s</strong> le <strong>%s</strong>.</p>
                        <p>Veuillez saisir le code ci-dessous pour confirmer votre r\u00e9servation :</p>
                        <div class="otp-block">
                            <div class="otp-code">%s</div>
                            <p class="otp-expiry">Ce code est valable pendant <strong>10 minutes</strong>.</p>
                        </div>
                        <div class="btn-wrapper"><a href="%s" class="btn" target="_blank">Finir ma r\u00e9servation</a></div>
                        <p>Si vous n\u2019avez pas effectu\u00e9 cette demande, ignorez simplement cet email.</p>
                        """, firstName, garageName, appointmentDate, otpCode, confirmUrl));
    }

    private String getEmailTemplate() {
        return """
                <!DOCTYPE html>
                <html lang="fr">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <meta http-equiv="X-UA-Compatible" content="IE=edge">
                    <title>{{title}}</title>
                    <style>
                        @import url('https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap');
                        * { margin: 0; padding: 0; box-sizing: border-box; }
                        body {
                            background-color: #ECEEF2;
                            font-family: 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
                            -webkit-font-smoothing: antialiased;
                            color: #1a1a2e;
                            line-height: 1.7;
                        }
                        .wrapper {
                            width: 100%;
                            padding: 48px 16px 56px;
                            background-color: #ECEEF2;
                        }
                        .email-container {
                            max-width: 620px;
                            margin: 0 auto;
                            background: #ffffff;
                            border-radius: 20px;
                            overflow: hidden;
                            box-shadow: 0 8px 40px rgba(0,0,0,0.10), 0 2px 8px rgba(0,0,0,0.06);
                        }
                        /* ── Header ── */
                        .header {
                            background: linear-gradient(140deg, #C94010 0%, #E8531A 45%, #FF7A45 80%, #FF9560 100%);
                            padding: 40px 44px 36px;
                            text-align: center;
                            position: relative;
                            overflow: hidden;
                        }
                        .header::before {
                            content: '';
                            position: absolute;
                            top: -50px; right: -50px;
                            width: 200px; height: 200px;
                            background: rgba(255,255,255,0.07);
                            border-radius: 50%;
                        }
                        .header::after {
                            content: '';
                            position: absolute;
                            bottom: -70px; left: -40px;
                            width: 220px; height: 220px;
                            background: rgba(255,255,255,0.04);
                            border-radius: 50%;
                        }
                        .brand-logo {
                            display: inline-flex;
                            align-items: center;
                            justify-content: center;
                            width: 58px; height: 58px;
                            background: rgba(255,255,255,0.22);
                            border-radius: 16px;
                            margin-bottom: 14px;
                            border: 1.5px solid rgba(255,255,255,0.3);
                        }
                        .brand-logo svg {
                            width: 30px; height: 30px;
                        }
                        .header h1 {
                            color: #ffffff;
                            font-size: 24px;
                            font-weight: 800;
                            letter-spacing: -0.5px;
                            text-shadow: 0 1px 4px rgba(0,0,0,0.18);
                            margin-bottom: 6px;
                        }
                        .header-subtitle {
                            display: inline-block;
                            color: rgba(255,255,255,0.88);
                            font-size: 13.5px;
                            font-weight: 500;
                            background: rgba(255,255,255,0.14);
                            border-radius: 20px;
                            padding: 4px 14px;
                            margin-top: 2px;
                        }
                        /* ── Content ── */
                        .content {
                            padding: 44px 44px 36px;
                        }
                        .content p {
                            font-size: 15.5px;
                            color: #374151;
                            margin-bottom: 18px;
                            line-height: 1.75;
                        }
                        .content p strong {
                            color: #111827;
                            font-weight: 700;
                        }
                        .greeting {
                            font-size: 17px !important;
                            color: #111827 !important;
                            font-weight: 600 !important;
                            margin-bottom: 10px !important;
                        }
                        /* ── Info card (bleu-gris / orange) ── */
                        .info-card {
                            background: #F9FAFB;
                            border: 1px solid #E5E7EB;
                            border-left: 5px solid #E8531A;
                            border-radius: 12px;
                            padding: 22px 26px;
                            margin: 24px 0;
                        }
                        .info-card .info-row {
                            display: flex;
                            align-items: flex-start;
                            padding: 10px 0;
                            font-size: 14.5px;
                            color: #4B5563;
                            border-bottom: 1px solid #F3F4F6;
                        }
                        .info-card .info-row:first-child { padding-top: 0; }
                        .info-card .info-row:last-child {
                            border-bottom: none;
                            padding-bottom: 0;
                        }
                        .info-card .info-row .label {
                            font-weight: 600;
                            color: #6B7280;
                            min-width: 170px;
                            font-size: 13px;
                            text-transform: uppercase;
                            letter-spacing: 0.4px;
                        }
                        .info-card .info-row .value {
                            color: #111827;
                            font-weight: 600;
                            font-size: 15px;
                        }
                        /* Téléphone : libellé au-dessus de la valeur, sinon la valeur tient sur 3 cm. */
                        @media (max-width: 480px) {
                            .info-row { display: block !important; }
                            .info-row .label { display: block; min-width: 0 !important; margin-bottom: 2px; }
                        }
                        /* ── Warning card (jaune/orange) ── */
                        .warning-card {
                            background: #FFFBEB;
                            border: 1px solid #FDE68A;
                            border-left: 5px solid #F59E0B;
                            border-radius: 12px;
                            padding: 22px 26px;
                            margin: 24px 0;
                        }
                        .warning-card .info-row {
                            display: flex;
                            align-items: flex-start;
                            padding: 10px 0;
                            font-size: 14.5px;
                            color: #92400E;
                            border-bottom: 1px solid #FEF3C7;
                        }
                        .warning-card .info-row:first-child { padding-top: 0; }
                        .warning-card .info-row:last-child {
                            border-bottom: none;
                            padding-bottom: 0;
                        }
                        .warning-card .info-row .label {
                            font-weight: 600;
                            color: #B45309;
                            min-width: 170px;
                            font-size: 13px;
                            text-transform: uppercase;
                            letter-spacing: 0.4px;
                        }
                        .warning-card .info-row .value {
                            color: #78350F;
                            font-weight: 700;
                            font-size: 15px;
                        }
                        /* ── Success card (vert) ── */
                        .success-card {
                            background: #F0FDF4;
                            border: 1px solid #BBF7D0;
                            border-left: 5px solid #22C55E;
                            border-radius: 12px;
                            padding: 22px 26px;
                            margin: 24px 0;
                        }
                        .success-card .info-row {
                            display: flex;
                            align-items: flex-start;
                            padding: 10px 0;
                            font-size: 14.5px;
                            color: #166534;
                            border-bottom: 1px solid #DCFCE7;
                        }
                        .success-card .info-row:first-child { padding-top: 0; }
                        .success-card .info-row:last-child {
                            border-bottom: none;
                            padding-bottom: 0;
                        }
                        .success-card .info-row .label {
                            font-weight: 600;
                            color: #15803D;
                            min-width: 170px;
                            font-size: 13px;
                            text-transform: uppercase;
                            letter-spacing: 0.4px;
                        }
                        .success-card .info-row .value {
                            color: #14532D;
                            font-weight: 700;
                            font-size: 15px;
                        }
                        /* ── CTA button ── */
                        .btn-wrapper {
                            text-align: center;
                            margin: 32px 0 12px;
                        }
                        .btn {
                            display: inline-block;
                            padding: 15px 40px;
                            background: linear-gradient(135deg, #D94E18 0%, #E8531A 50%, #FF6B35 100%);
                            color: #ffffff !important;
                            text-decoration: none;
                            font-size: 15.5px;
                            font-weight: 700;
                            border-radius: 12px;
                            letter-spacing: -0.1px;
                            box-shadow: 0 6px 20px rgba(232,83,26,0.38), 0 2px 6px rgba(232,83,26,0.2);
                        }
                        /* ── OTP code block ── */
                        .otp-block {
                            text-align: center;
                            margin: 32px 0;
                        }
                        .otp-code {
                            display: inline-block;
                            background: linear-gradient(135deg, #FFF7F0, #FFF3EC);
                            border: 2.5px solid #E8531A;
                            border-radius: 14px;
                            padding: 20px 44px;
                            font-size: 40px;
                            font-weight: 800;
                            letter-spacing: 16px;
                            color: #E8531A;
                            box-shadow: 0 4px 16px rgba(232,83,26,0.15);
                        }
                        .otp-expiry {
                            margin-top: 12px;
                            font-size: 13px;
                            color: #9CA3AF;
                        }
                        /* ── Divider ── */
                        .divider {
                            height: 1px;
                            background: linear-gradient(to right, transparent, #E5E7EB 30%, #E5E7EB 70%, transparent);
                            margin: 28px 0;
                        }
                        /* ── Footer ── */
                        .footer {
                            background: #F9FAFB;
                            border-top: 3px solid #E8531A;
                            padding: 28px 44px;
                            text-align: center;
                        }
                        .footer-brand {
                            font-size: 14px;
                            font-weight: 700;
                            color: #E8531A;
                            margin-bottom: 8px;
                            letter-spacing: -0.2px;
                        }
                        .footer p {
                            font-size: 12px;
                            color: #9CA3AF;
                            margin-bottom: 3px;
                            line-height: 1.6;
                        }
                        .footer a {
                            color: #E8531A;
                            text-decoration: none;
                        }
                        /* ── Link fallback ── */
                        .link-fallback {
                            background: #F3F4F6;
                            border-radius: 10px;
                            padding: 12px 16px;
                            margin-top: 14px;
                            font-size: 13px;
                            color: #6B7280;
                            word-break: break-all;
                            line-height: 1.6;
                        }
                        .link-fallback a {
                            color: #E8531A;
                        }
                    </style>
                </head>
                <body>
                    <div class="wrapper">
                        <div class="email-container">
                            <div class="header">
                                <div class="brand-logo">
                                    <svg viewBox="0 0 24 24" fill="none" stroke="white" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
                                        <path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/>
                                    </svg>
                                </div>
                                <h1>Mon Petit Atelier</h1>
                                <span class="header-subtitle">{{preheader}}</span>
                            </div>
                            <div class="content">
                                {{content}}
                            </div>
                            <div class="footer">
                                <p class="footer-brand">Mon Petit Atelier</p>
                                <p>&copy; 2026 Mon Petit Atelier &mdash; Tous droits r&eacute;serv&eacute;s.</p>
                                <p>Cet email a &eacute;t&eacute; envoy&eacute; automatiquement, merci de ne pas y r&eacute;pondre.</p>
                                {{unsubscribe}}
                            </div>
                        </div>
                    </div>
                </body>
                </html>
                """;
    }

    @Async
    public void sendWeeklyHealthReport(String to, String ownerFirstName, String garageName,
                                       java.math.BigDecimal caLastWeek, long pendingQuotes,
                                       long upcomingCt, long inactiveVehicles) {
        String preheader = "Bilan semaine — " + garageName;
        String caFormatted = String.format("%,.2f €", caLastWeek).replace(',', '\u00A0').replace('.', ',');

        StringBuilder items = new StringBuilder();
        items.append(statItem("CA semaine écoulée", caFormatted, "#16a34a"));
        items.append(statItem("Devis en attente de réponse", String.valueOf(pendingQuotes), "#d97706"));
        items.append(statItem("Contrôles techniques à venir (30 j)", String.valueOf(upcomingCt), "#0284c7"));
        items.append(statItem("Véhicules inactifs depuis +12 mois", String.valueOf(inactiveVehicles), "#9333ea"));

        String tips = buildWeeklyTips(pendingQuotes, upcomingCt, inactiveVehicles);

        String content = """
                <h2 style="margin:0 0 6px;font-size:22px;font-weight:700;color:#1F2937;">Bonjour %s &#128075;</h2>
                <p style="margin:0 0 24px;color:#6B7280;font-size:15px;">Voici le bilan de la semaine &#233;coul&#233;e pour <strong>%s</strong>.</p>
                <table width="100%%" cellpadding="0" cellspacing="0" border="0"><tr>%s</tr></table>
                %s
                """.formatted(ownerFirstName != null ? ownerFirstName : "cher partenaire", garageName, items, tips);

        String html = getEmailTemplate()
                .replace("{{preheader}}", preheader)
                .replace("{{content}}", content);
        sendEmail(to, "\uD83D\uDCCA Bilan hebdo — " + garageName, html);
    }

    private String statItem(String label, String value, String color) {
        return """
                <td style="width:50%%;vertical-align:top;padding:0 6px 12px 0;">
                  <div style="background:#F9FAFB;border:1px solid #E5E7EB;border-top:3px solid %s;
                       border-radius:8px;padding:16px;">
                    <div style="font-size:11px;font-weight:700;text-transform:uppercase;
                         letter-spacing:0.8px;color:#6B7280;margin-bottom:6px;">%s</div>
                    <div style="font-size:24px;font-weight:800;color:%s;">%s</div>
                  </div>
                </td>
                """.formatted(color, label, color, value);
    }

    private String buildWeeklyTips(long pendingQuotes, long upcomingCt, long inactiveVehicles) {
        if (pendingQuotes == 0 && upcomingCt == 0 && inactiveVehicles == 0) return "";
        StringBuilder tips = new StringBuilder();
        tips.append("""
                <div style="background:#FFFBEB;border:1px solid #FDE68A;border-left:4px solid #F59E0B;
                     border-radius:6px;padding:14px 16px;margin-top:20px;">
                  <p style="margin:0 0 8px;font-weight:700;color:#92400E;font-size:13px;">
                    &#128161; Actions recommand&#233;es cette semaine</p>
                  <ul style="margin:0;padding-left:18px;color:#78350F;font-size:13px;line-height:1.8;">
                """);
        if (pendingQuotes > 0)
            tips.append("<li>%d devis en attente &mdash; pensez &agrave; relancer vos clients !</li>".formatted(pendingQuotes));
        if (upcomingCt > 0)
            tips.append("<li>%d v&eacute;hicule(s) avec CT &agrave; venir &mdash; proposez un rendez-vous.</li>".formatted(upcomingCt));
        if (inactiveVehicles > 0)
            tips.append("<li>%d v&eacute;hicule(s) sans passage depuis plus d&apos;un an &mdash; une relance peut g&eacute;n&eacute;rer du CA.</li>".formatted(inactiveVehicles));
        tips.append("</ul></div>");
        return tips.toString();
    }

    /** Notification au client que son RDV a été annulé par le garage. */
    public void sendAppointmentCancelledByGarageEmail(UUID garageId, String to, String firstName, String garageName,
                                                       String appointmentDate, String serviceName) {
        String subject = "Votre rendez-vous a été annulé - " + garageName;
        String html = getEmailTemplate()
                .replace("{{title}}", "Rendez-vous annulé")
                .replace("{{preheader}}", garageName + " a annulé votre rendez-vous")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Nous sommes désolés de vous informer que votre rendez-vous chez <strong>%s</strong> a dû être annulé.</p>
                        <div class="warning-card">
                            <div class="info-row"><span class="label">Date &amp; heure</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Prestation</span><span class="value">%s</span></div>
                        </div>
                        <p>Nous vous invitons à prendre un nouveau rendez-vous à votre convenance.</p>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Reprendre rendez-vous</a>
                        </div>
                        <p style="font-size:13px;color:#6B7280;text-align:center;">Nous nous excusons pour la gêne occasionnée.</p>
                        """, firstName, garageName, appointmentDate, serviceName, appProperties.getUrl()));
        sendEmail(garageId, to, subject, html);
    }

    /** Confirmation au client que son acceptation de devis a bien été enregistrée. */
    public void sendQuoteAcceptedConfirmationEmail(String to, String firstName, String garageName,
                                                    String quoteNumber, String totalTtc) {
        String subject = "Devis " + quoteNumber + " accepté - " + garageName;
        String html = getEmailTemplate()
                .replace("{{title}}", "Devis accepté !")
                .replace("{{preheader}}", "Votre acceptation a bien été enregistrée")
                .replace("{{content}}", String.format("""
                        <p class="greeting">Bonjour %s !</p>
                        <p>Votre acceptation du devis <strong>%s</strong> a bien été enregistrée par <strong>%s</strong>.</p>
                        <div class="success-card">
                            <div class="info-row"><span class="label">Numéro de devis</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Montant TTC</span><span class="value"><strong>%s €</strong></span></div>
                        </div>
                        <p>Le garage va prendre contact avec vous pour planifier les travaux.</p>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/devis" class="btn" target="_blank">Voir mes devis</a>
                        </div>
                        """, firstName, quoteNumber, garageName, quoteNumber, totalTtc, appProperties.getUrl()));
        sendEmail(to, subject, html);
    }

    /** Confirmation au client que son refus de devis a bien été enregistré. */
    public void sendQuoteRefusedConfirmationEmail(UUID garageId, String to, String firstName, String garageName,
                                                   String quoteNumber) {
        String subject = "Devis " + quoteNumber + " refusé - " + garageName;
        String html = getEmailTemplate()
                .replace("{{title}}", "Refus de devis enregistré")
                .replace("{{preheader}}", "Votre refus a bien été pris en compte")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Votre refus du devis <strong>%s</strong> a bien été pris en compte par <strong>%s</strong>.</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">Numéro de devis</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Statut</span><span class="value">Refusé</span></div>
                        </div>
                        <p>N'hésitez pas à nous contacter si vous souhaitez obtenir un nouveau devis ou si vous avez des questions.</p>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/devis" class="btn" target="_blank">Voir mes devis</a>
                        </div>
                        """, firstName, quoteNumber, garageName, quoteNumber, appProperties.getUrl()));
        sendEmail(garageId, to, subject, html);
    }

    /** Notification "véhicule prêt" au client lorsqu'un OR est clôturé. */
    public void sendVehicleReadyEmail(String to, String firstName, String garageName,
                                       String orderNumber, String vehicleInfo) {
        String subject = "Votre véhicule est prêt - " + garageName;
        String html = getEmailTemplate()
                .replace("{{title}}", "Votre véhicule est prêt !")
                .replace("{{preheader}}", "Vos travaux sont terminés, vous pouvez récupérer votre véhicule")
                .replace("{{content}}", String.format("""
                        <p class="greeting">Bonne nouvelle, %s !</p>
                        <p>Les travaux sur votre véhicule sont terminés. Vous pouvez venir le récupérer chez <strong>%s</strong>.</p>
                        <div class="success-card">
                            <div class="info-row"><span class="label">Véhicule</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Référence OR</span><span class="value">%s</span></div>
                        </div>
                        <p>N'hésitez pas à contacter le garage si vous avez des questions sur les travaux réalisés.</p>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/reparations" class="btn" target="_blank">Voir les détails</a>
                        </div>
                        """, firstName, garageName, vehicleInfo, orderNumber, appProperties.getUrl()));
        sendEmail(to, subject, html);
    }

    /** Reçu de paiement au client après règlement d'une facture. */
    public void sendInvoicePaidReceiptEmail(UUID garageId, String to, String firstName, String garageName,
                                             String invoiceNumber, String totalTtc, String paymentDate) {
        String subject = "Paiement reçu - Facture " + invoiceNumber;
        String html = getEmailTemplate()
                .replace("{{title}}", "Paiement confirmé")
                .replace("{{preheader}}", "Votre règlement a bien été enregistré")
                .replace("{{content}}", String.format("""
                        <p class="greeting">Merci, %s !</p>
                        <p>Votre règlement pour la facture <strong>%s</strong> émise par <strong>%s</strong> a bien été enregistré.</p>
                        <div class="success-card">
                            <div class="info-row"><span class="label">Numéro de facture</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Montant réglé</span><span class="value"><strong>%s €</strong></span></div>
                            <div class="info-row"><span class="label">Date de paiement</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/factures" class="btn" target="_blank">Voir ma facture</a>
                        </div>
                        <p style="font-size:13px;color:#6B7280;text-align:center;">Merci pour votre confiance !</p>
                        """, firstName, invoiceNumber, garageName, invoiceNumber, totalTtc, paymentDate, appProperties.getUrl()));
        sendEmail(garageId, to, subject, html);
    }

    /** Notification au client d'un nouveau message envoyé par le garage. */
    public void sendNewMessageFromGarageEmail(UUID garageId, String to, String firstName, String garageName,
                                               String messageContent, String appointmentDate) {
        firstName = esc(firstName); garageName = esc(garageName); messageContent = esc(messageContent);
        String subject = "Nouveau message de " + garageName;
        String html = getEmailTemplate()
                .replace("{{title}}", "Nouveau message")
                .replace("{{preheader}}", garageName + " vous a envoyé un message")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p><strong>%s</strong> vous a envoyé un message concernant votre rendez-vous du <strong>%s</strong> :</p>
                        <div class="info-card">
                            <p style="font-size:15px;color:#111827;font-style:italic;margin:0;">"%s"</p>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/rendez-vous" class="btn" target="_blank">Voir le message</a>
                        </div>
                        """, firstName, garageName, appointmentDate, messageContent, appProperties.getUrl()));
        sendEmail(garageId, to, subject, html);
    }

    /** Enregistre un email dans la file d'attente plutôt que de l'envoyer directement. */
    public void enqueueEmail(java.util.UUID garageId, String to, String subject, String htmlContent) {
        EmailQueue entry = EmailQueue.builder()
                .garageId(garageId)
                .recipient(to)
                .subject(subject)
                .body(htmlContent)
                .status(EmailQueueStatus.PENDING)
                .build();
        emailQueueRepository.save(entry);
    }

    /** Envoi brut d'un email HTML (utilisé par le processeur de file d'attente).
     *  N'utilise PAS createQueueEntry pour éviter la création d'entrées dupliquées. */
    public void sendRawEmail(String to, String subject, String htmlBody) {
        if (!mailProperties.isEnabled() || isDemoSandboxEmail(null, to)) {
            return;
        }
        String provider = mailProperties.getProvider() != null ? mailProperties.getProvider().toLowerCase() : "smtp";
        if ("resend".equals(provider)) {
            sendWithResend(to, subject, htmlBody, null, null);
            return;
        }
        if (mailSender == null) {
            return;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailProperties.getFrom(), mailProperties.getFromName());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
            mailSender.send(message);
            log.info("✅ Email sent successfully to: {} via SMTP (queue)", LogMask.email(to));
        } catch (Exception e) {
            throw new RuntimeException("Failed to send email", e);
        }
    }

    /** Habille un contenu HTML du gabarit commun des e-mails Mon Petit Atelier. */
    public String renderLayout(String title, String preheader, String contentHtml) {
        return stripUnsubscribePlaceholder(getEmailTemplate()
                .replace("{{title}}", esc(title))
                .replace("{{preheader}}", esc(preheader))
                .replace("{{content}}", contentHtml));
    }

    /**
     * Envoi immédiat d'un e-mail écrit par l'équipe (messagerie admin), avec une adresse
     * d'expédition et une adresse de réponse propres. Synchrone : l'écran dit tout de suite si
     * l'envoi a échoué. Renvoie l'identifiant donné par Resend (null en SMTP ou hors envoi réel).
     * L'envoi est inscrit dans la file d'e-mails, comme les autres.
     */
    public String sendDirect(String fromAddress, String fromName, String replyTo, String to,
                             String subject, String htmlContent, Map<String, String> headers) {
        log.info("[EMAIL →{}] \"{}\" (messagerie admin)", LogMask.email(to), subject);
        EmailQueue queueEntry = createQueueEntry(null, to, subject, htmlContent);
        String from = fromName == null || fromName.isBlank() ? fromAddress : fromName + " <" + fromAddress + ">";
        try {
            if (!mailProperties.isEnabled()) {
                log.warn("[EMAIL] mail.enabled=false — email non envoyé (mode dev/test)");
                logEmail(to, subject, htmlContent);
                markQueueEntryAsSent(queueEntry);
                return null;
            }
            String provider = mailProperties.getProvider() != null ? mailProperties.getProvider().toLowerCase() : "smtp";
            if ("resend".equals(provider)) {
                if (mailProperties.getResendApiKey() == null || mailProperties.getResendApiKey().isBlank()) {
                    throw new EmailSendException(0, "RESEND_API_KEY manquant");
                }
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("from", from);
                payload.put("to", List.of(to));
                payload.put("subject", subject);
                payload.put("html", htmlContent);
                if (replyTo != null && !replyTo.isBlank()) {
                    payload.put("reply_to", List.of(replyTo));
                }
                if (headers != null && !headers.isEmpty()) {
                    payload.put("headers", headers);
                }
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(mailProperties.getResendBaseUrl() + "/emails"))
                        .header("Authorization", "Bearer " + mailProperties.getResendApiKey())
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(10))
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload), StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    log.error("[EMAIL] ✗ Resend a refusé l'envoi (HTTP {}) → {}", response.statusCode(), response.body());
                    throw new EmailSendException(response.statusCode(), "Resend a refusé l'envoi (HTTP " + response.statusCode() + ")");
                }
                markQueueEntryAsSent(queueEntry);
                var node = objectMapper.readTree(response.body());
                return node.hasNonNull("id") ? node.get("id").asText() : null;
            }
            if (mailSender == null) {
                logEmail(to, subject, htmlContent);
                markQueueEntryAsSent(queueEntry);
                return null;
            }
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress, fromName);
            helper.setTo(to);
            if (replyTo != null && !replyTo.isBlank()) {
                helper.setReplyTo(replyTo);
            }
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            if (headers != null) {
                for (Map.Entry<String, String> h : headers.entrySet()) {
                    message.setHeader(h.getKey(), h.getValue());
                }
            }
            mailSender.send(message);
            markQueueEntryAsSent(queueEntry);
            return null;
        } catch (EmailSendException e) {
            markQueueEntryAsFailed(queueEntry, e);
            throw e;
        } catch (Exception e) {
            markQueueEntryAsFailed(queueEntry, e);
            throw new EmailSendException(0, "Envoi impossible : " + e.getMessage());
        }
    }

    /** Vérifie si un client peut recevoir des emails (pas de désinscription). */
    public boolean canEmailClient(Client client) {
        return client.getEmail() != null && !client.getEmail().isBlank() && !client.isEmailOptOut();
    }

    /** Construit le lien de désinscription pour un client. */
    public String buildUnsubscribeLink(Client client, String appUrl) {
        if (client.getUnsubscribeToken() == null || client.getUnsubscribeToken().isBlank()) {
            return "";
        }
        return appUrl + "/desinscription?token=" + client.getUnsubscribeToken();
    }

    /**
     * Bloc de désinscription injecté dans le pied du gabarit, à la place de {@code {{unsubscribe}}}.
     *
     * <p>Réservé aux rappels récurrents (impayés, CT, révision, relance de devis, RDV H-2) : ce sont
     * les seuls e-mails que {@code emailOptOut} coupe. Les envois contractuels (facture émise, RDV
     * confirmé, véhicule prêt) n'en portent pas et gardent le pied inchangé.
     */
    private String renderUnsubscribeFooter(String unsubscribeLink) {
        if (unsubscribeLink == null || unsubscribeLink.isBlank()) {
            return "";
        }
        return String.format("""
                <p style="margin-top:10px;">
                    Vous recevez cet e-mail car votre garage vous suit comme client.
                    <a href="%s" target="_blank">Ne plus recevoir les rappels automatiques</a>.
                </p>
                """, unsubscribeLink);
    }

    /** Retire le placeholder du gabarit quand aucun lien de désinscription n'est fourni. */
    private String stripUnsubscribePlaceholder(String html) {
        return html != null ? html.replace("{{unsubscribe}}", "") : null;
    }

    /** Envoie un email de test basé sur un type de template. */
    public void sendTestEmail(String recipientEmail, String templateType) {
        String subject = "[Test] Template : " + templateType;
        String html = """
                <div style="font-family:Arial,sans-serif;max-width:600px;margin:auto;padding:24px;border:1px solid #e5e7eb;border-radius:8px;">
                  <h2 style="color:#E8531A;">Email de test — %s</h2>
                  <p>Ceci est un email de test envoyé depuis les paramètres d'automatisation de Mon Petit Atelier.</p>
                  <p><strong>Template testé :</strong> %s</p>
                  <p style="color:#6b7280;font-size:12px;">Cet email a été généré automatiquement. Vous pouvez l'ignorer.</p>
                </div>
                """.formatted(templateType, templateType);
        sendEmail(recipientEmail, subject, html);
    }
}
