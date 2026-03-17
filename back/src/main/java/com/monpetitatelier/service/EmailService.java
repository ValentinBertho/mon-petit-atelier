package com.monpetitatelier.service;

import com.monpetitatelier.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.monpetitatelier.config.MailProperties;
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
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;
    private final MailProperties mailProperties;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public EmailService(
            @org.springframework.beans.factory.annotation.Autowired(required = false) JavaMailSender mailSender,
            MailProperties mailProperties,
            AppProperties appProperties,
            ObjectMapper objectMapper
    ) {
        this.mailSender = mailSender;
        this.mailProperties = mailProperties;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
    }

    @Async
    public void sendEmail(String to, String subject, String htmlContent) {
        sendEmailWithAttachment(to, subject, htmlContent, null, null);
    }

    @Async
    public void sendEmailWithAttachment(String to, String subject, String htmlContent,
                                        byte[] attachmentBytes, String attachmentFilename) {
        if (!mailProperties.isEnabled()) {
            logEmail(to, subject, htmlContent);
            return;
        }

        String provider = mailProperties.getProvider() != null ? mailProperties.getProvider().toLowerCase() : "smtp";
        if ("resend".equals(provider)) {
            sendWithResend(to, subject, htmlContent, attachmentBytes, attachmentFilename);
            return;
        }

        if (mailSender == null) {
            logEmail(to, subject, htmlContent);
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
                helper.addAttachment(attachmentFilename, new ByteArrayDataSource(attachmentBytes, "application/pdf"));
            }
            mailSender.send(message);
            log.info("✅ Email sent successfully to: {} via SMTP", to);
        } catch (MessagingException e) {
            log.error("❌ Failed to send SMTP email to: {}", to, e);
            throw new RuntimeException("Failed to send email", e);
        } catch (Exception e) {
            log.error("❌ Unexpected error sending SMTP email to: {}", to, e);
            throw new RuntimeException("Unexpected error sending email", e);
        }
    }

    private void logEmail(String to, String subject, String htmlContent) {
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
                log.warn("Resend provider configured but RESEND_API_KEY is missing. Falling back to log-only mode.");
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

            String body = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(mailProperties.getResendBaseUrl() + "/emails"))
                    .header("Authorization", "Bearer " + mailProperties.getResendApiKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                log.info("✅ Email sent successfully to: {} via Resend", to);
                return;
            }

            log.error("❌ Resend email failed (status={}): {}", status, response.body());
            throw new RuntimeException("Failed to send email via Resend");
        } catch (Exception e) {
            log.error("❌ Unexpected error sending Resend email to: {}", to, e);
            throw new RuntimeException("Unexpected error sending Resend email", e);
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

    public void sendFirstConnectionEmail(String to, String firstName, String token) {
        String resetLink = appProperties.getUrl() + "/auth/first-connection?token=" + token;
        String subject = "Bienvenue - Définissez votre mot de passe";
        String htmlContent = buildFirstConnectionEmail(firstName, resetLink);
        sendEmail(to, subject, htmlContent);
    }

    public void sendPasswordResetEmail(String to, String firstName, String token) {
        String resetLink = appProperties.getUrl() + "/auth/reset-password?token=" + token;
        String subject = "Réinitialisation de votre mot de passe";
        String htmlContent = buildPasswordResetEmail(firstName, resetLink);
        sendEmail(to, subject, htmlContent);
    }

    public void sendOtpEmail(String to, String firstName, String otpCode,
                             String garageName, java.time.LocalDateTime appointmentTime) {
        String formattedDate = appointmentTime.format(
                java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy \u00e0 HH:mm"));
        String subject = "Votre code de confirmation - " + garageName;
        String htmlContent = buildOtpEmail(firstName, otpCode, garageName, formattedDate);
        sendEmail(to, subject, htmlContent);
    }

    public void sendAppointmentConfirmationEmail(String to, String firstName, String garageName,
                                                  String appointmentDate, String serviceName) {
        String subject = "Confirmation de votre rendez-vous";
        String htmlContent = buildAppointmentConfirmationEmail(firstName, garageName, appointmentDate, serviceName);
        sendEmail(to, subject, htmlContent);
    }

    /** Rappel de rendez-vous J-1. */
    public void sendAppointmentReminderEmail(String to, String firstName, String garageName,
                                             String appointmentDate, String serviceName) {
        String subject = "Rappel : votre rendez-vous demain - " + garageName;
        String htmlContent = getEmailTemplate()
                .replace("{{title}}", "Rappel de rendez-vous")
                .replace("{{preheader}}", "Votre rendez-vous est demain")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Petit rappel : vous avez un rendez-vous <strong>demain</strong> chez <strong>%s</strong>.</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">Date</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Prestation</span><span class="value">%s</span></div>
                        </div>
                        <p style="color:#6B7280;font-size:14px;">En cas d'empêchement, pensez à annuler votre rendez-vous depuis votre espace client.</p>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/rendez-vous" class="btn" target="_blank">Gérer mon rendez-vous</a>
                        </div>
                        <p>À demain !</p>
                        """, firstName, garageName, appointmentDate, serviceName, appProperties.getUrl()));
        sendEmail(to, subject, htmlContent);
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

    /** Notification de changement de statut d'ordre de réparation. */
    public void sendRepairOrderStatusChangedEmail(String to, String firstName, String garageName,
                                                   String orderNumber, String newStatus) {
        String statusLabel = switch (newStatus) {
            case "IN_PROGRESS"    -> "En cours";
            case "WAITING_PARTS"  -> "En attente de pièces";
            case "COMPLETED"      -> "Terminé";
            case "CANCELLED"      -> "Annulé";
            default               -> newStatus;
        };
        String subject = "Votre véhicule : " + statusLabel + " - " + garageName;
        String htmlContent = getEmailTemplate()
                .replace("{{title}}", "Mise à jour de votre ordre de réparation")
                .replace("{{preheader}}", "Le statut de votre véhicule a changé")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Le statut de votre véhicule en réparation chez <strong>%s</strong> vient d'être mis à jour.</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">Référence OR</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Nouveau statut</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/reparations" class="btn" target="_blank">Suivre mon véhicule</a>
                        </div>
                        """, firstName, garageName, orderNumber, statusLabel, appProperties.getUrl()));
        sendEmail(to, subject, htmlContent);
    }

    /** Appointment reminder H-2 with magic cancel link. */
    public void sendAppointmentReminderH2Email(String to, String firstName, String garageName,
                                               String appointmentDate, String serviceName,
                                               String cancelLink, String garagePhone) {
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
                        phoneBlock));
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
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Super ! Votre rendez-vous chez <strong>%s</strong> est confirmé. Retrouvez tous les détails ci-dessous.</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">Garage</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Date &amp; heure</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Prestation</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Voir mon rendez-vous</a>
                        </div>
                        <p style="font-size:13px;color:#6B7280;text-align:center;">Pour annuler ou modifier, cliquez sur le lien ci-dessus.</p>
                        <p>À bientôt !</p>
                        """, firstName, garageName, garageName, appointmentDate, serviceName, viewLink));
        sendEmail(to, subject, html);
    }

    /** Annulation RDV client → notif garage. */
    public void sendAppointmentCancelledByClientEmail(String to, String garageName,
                                                       String clientName, String appointmentDate,
                                                       String serviceName, String reason) {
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

    /** Email suggérant de nouveaux créneaux après annulation. */
    public void sendSlotSuggestionsEmail(String to, String firstName, String garageName,
                                         java.util.List<String> slots, String bookingUrl) {
        StringBuilder slotsHtml = new StringBuilder();
        for (String slot : slots) {
            slotsHtml.append("<div class='info-row'><span class='value'>")
                     .append(slot)
                     .append("</span></div>");
        }
        String subject = "Nouveaux créneaux disponibles - " + garageName;
        String html = getEmailTemplate()
                .replace("{{title}}", "Reprenez rendez-vous")
                .replace("{{preheader}}", "Des créneaux sont disponibles pour vous")
                .replace("{{content}}", String.format("""
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Suite à l'annulation de votre rendez-vous chez <strong>%s</strong>, voici les prochains créneaux disponibles :</p>
                        <div class="info-card">%s</div>
                        <div class="btn-wrapper">
                            <a href="%s" class="btn" target="_blank">Prendre rendez-vous</a>
                        </div>
                        """, firstName, garageName, slotsHtml, bookingUrl));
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
                                        String signLink, int daysSinceSent) {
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
                        """, firstName, intro, quoteNumber, totalTtc, validUntil, signLink));
        sendEmail(to, subject, html);
    }

    /** Envoi d'une facture avec PJ PDF et lien de consultation. */
    public void sendInvoiceWithPdfEmail(String to, String firstName, String garageName,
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
        sendEmailWithAttachment(to, subject, html, pdfBytes, "Facture-" + invoiceNumber + ".pdf");
    }

    /** Relance facture impayée J+3, J+7, J+14. */
    public void sendInvoiceUnpaidReminderEmail(String to, String firstName, String garageName,
                                                String invoiceNumber, String totalTtc, String dueDate,
                                                String viewLink, int daysSinceSent) {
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
                        """, firstName, intro, invoiceNumber, totalTtc, dueDate, viewLink));
        sendEmail(to, subject, html);
    }

    /** Rappel contrôle technique. */
    public void sendMotReminderEmail(String to, String firstName, String garageName,
                                      String vehicleInfo, String motDate, String bookingUrl, int daysLeft) {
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
                        """, firstName, urgencyText, vehicleInfo, motDate, bookingUrl, garageName));
        sendEmail(to, subject, html);
    }

    /** Relance devis avant expiration. */
    public void sendQuoteExpirationReminderEmail(String to, String firstName, String garageName,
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
        sendEmail(to, subject, htmlContent);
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
                        <p>Bonjour <strong>%s</strong>,</p>
                        <p>Votre rendez-vous a bien été confirmé. Nous vous attendons !</p>
                        <div class="info-card">
                            <div class="info-row"><span class="label">Garage</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Date</span><span class="value">%s</span></div>
                            <div class="info-row"><span class="label">Prestation</span><span class="value">%s</span></div>
                        </div>
                        <div class="btn-wrapper">
                            <a href="%s/mon-espace/rendez-vous" class="btn" target="_blank">Voir mon rendez-vous</a>
                        </div>
                        <p>À bientôt !</p>
                        """, firstName, garageName, appointmentDate, serviceName, appProperties.getUrl()));
    }

    private String buildOtpEmail(String firstName, String otpCode, String garageName, String appointmentDate) {
        return getEmailTemplate()
                .replace("{{title}}", "Code de confirmation")
                .replace("{{preheader}}", "Votre code pour confirmer votre rendez-vous")
                .replace("{{content}}", String.format("""
                        <p>Bonjour %s,</p>
                        <p>Vous avez demand\u00e9 \u00e0 r\u00e9server un rendez-vous chez <strong>%s</strong> le <strong>%s</strong>.</p>
                        <p>Veuillez saisir le code ci-dessous pour confirmer votre r\u00e9servation :</p>
                        <div style="text-align:center; margin: 30px 0;">
                            <div style="display:inline-block; background:#f4f4f4; border:2px solid #007bff; border-radius:8px; padding:20px 40px;">
                                <span style="font-size:36px; font-weight:bold; letter-spacing:10px; color:#007bff;">%s</span>
                            </div>
                        </div>
                        <p style="text-align:center; color:#6c757d; font-size:14px;">Ce code est valable pendant <strong>10 minutes</strong>.</p>
                        <p>Si vous n\u2019avez pas effectu\u00e9 cette demande, ignorez simplement cet email.</p>
                        """, firstName, garageName, appointmentDate, otpCode));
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
                        @import url('https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap');
                        * { margin: 0; padding: 0; box-sizing: border-box; }
                        body {
                            background-color: #F0F2F5;
                            font-family: 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
                            -webkit-font-smoothing: antialiased;
                            color: #1a1a2e;
                            line-height: 1.6;
                        }
                        .wrapper {
                            width: 100%%;
                            padding: 40px 16px;
                            background-color: #F0F2F5;
                        }
                        .email-container {
                            max-width: 600px;
                            margin: 0 auto;
                            background: #ffffff;
                            border-radius: 16px;
                            overflow: hidden;
                            box-shadow: 0 4px 24px rgba(0,0,0,0.08);
                        }
                        /* ── Header ── */
                        .header {
                            background: linear-gradient(135deg, #E8531A 0%%, #FF7A45 60%%, #FF9A5E 100%%);
                            padding: 36px 40px;
                            text-align: center;
                            position: relative;
                            overflow: hidden;
                        }
                        .header::before {
                            content: '';
                            position: absolute;
                            top: -40px; right: -40px;
                            width: 160px; height: 160px;
                            background: rgba(255,255,255,0.08);
                            border-radius: 50%%;
                        }
                        .header::after {
                            content: '';
                            position: absolute;
                            bottom: -60px; left: -30px;
                            width: 200px; height: 200px;
                            background: rgba(255,255,255,0.05);
                            border-radius: 50%%;
                        }
                        .brand-logo {
                            display: inline-flex;
                            align-items: center;
                            justify-content: center;
                            width: 52px; height: 52px;
                            background: rgba(255,255,255,0.2);
                            border-radius: 14px;
                            margin-bottom: 12px;
                        }
                        .brand-logo svg {
                            width: 28px; height: 28px;
                        }
                        .header h1 {
                            color: #ffffff;
                            font-size: 22px;
                            font-weight: 700;
                            letter-spacing: -0.3px;
                            text-shadow: 0 1px 3px rgba(0,0,0,0.15);
                        }
                        .header p {
                            color: rgba(255,255,255,0.82);
                            font-size: 13px;
                            margin-top: 4px;
                        }
                        /* ── Content ── */
                        .content {
                            padding: 40px 40px 32px;
                        }
                        .content p {
                            font-size: 15px;
                            color: #374151;
                            margin-bottom: 14px;
                        }
                        .content p strong {
                            color: #111827;
                        }
                        /* Info card */
                        .info-card {
                            background: #F8FAFC;
                            border: 1px solid #E2E8F0;
                            border-left: 4px solid #E8531A;
                            border-radius: 10px;
                            padding: 20px 22px;
                            margin: 22px 0;
                        }
                        .info-card .info-row {
                            display: flex;
                            align-items: flex-start;
                            padding: 6px 0;
                            font-size: 14px;
                            color: #4B5563;
                            border-bottom: 1px solid #EDF2F7;
                        }
                        .info-card .info-row:last-child {
                            border-bottom: none;
                            padding-bottom: 0;
                        }
                        .info-card .info-row .label {
                            font-weight: 600;
                            color: #374151;
                            min-width: 160px;
                        }
                        .info-card .info-row .value {
                            color: #1a1a2e;
                            font-weight: 500;
                        }
                        /* Warning card (for quotes) */
                        .warning-card {
                            background: #FFFBEB;
                            border: 1px solid #FDE68A;
                            border-left: 4px solid #F59E0B;
                            border-radius: 10px;
                            padding: 20px 22px;
                            margin: 22px 0;
                        }
                        .warning-card .info-row {
                            display: flex;
                            align-items: flex-start;
                            padding: 6px 0;
                            font-size: 14px;
                            color: #92400E;
                            border-bottom: 1px solid #FEF3C7;
                        }
                        .warning-card .info-row:last-child {
                            border-bottom: none;
                            padding-bottom: 0;
                        }
                        .warning-card .info-row .label {
                            font-weight: 600;
                            color: #92400E;
                            min-width: 160px;
                        }
                        .warning-card .info-row .value {
                            color: #78350F;
                            font-weight: 600;
                        }
                        /* CTA button */
                        .btn-wrapper {
                            text-align: center;
                            margin: 28px 0 8px;
                        }
                        .btn {
                            display: inline-block;
                            padding: 14px 36px;
                            background: linear-gradient(135deg, #E8531A 0%%, #FF6B35 100%%);
                            color: #ffffff !important;
                            text-decoration: none;
                            font-size: 15px;
                            font-weight: 600;
                            border-radius: 10px;
                            letter-spacing: -0.1px;
                            box-shadow: 0 4px 14px rgba(232,83,26,0.35);
                        }
                        /* OTP code block */
                        .otp-block {
                            text-align: center;
                            margin: 28px 0;
                        }
                        .otp-code {
                            display: inline-block;
                            background: linear-gradient(135deg, #F8FAFC, #EEF2FF);
                            border: 2px solid #E8531A;
                            border-radius: 12px;
                            padding: 18px 40px;
                            font-size: 38px;
                            font-weight: 700;
                            letter-spacing: 14px;
                            color: #E8531A;
                        }
                        .otp-expiry {
                            margin-top: 10px;
                            font-size: 13px;
                            color: #9CA3AF;
                        }
                        /* Divider */
                        .divider {
                            height: 1px;
                            background: linear-gradient(to right, transparent, #E5E7EB, transparent);
                            margin: 24px 0;
                        }
                        /* Footer */
                        .footer {
                            background: #F8FAFC;
                            border-top: 1px solid #E5E7EB;
                            padding: 24px 40px;
                            text-align: center;
                        }
                        .footer p {
                            font-size: 12px;
                            color: #9CA3AF;
                            margin-bottom: 4px;
                        }
                        .footer a {
                            color: #E8531A;
                            text-decoration: none;
                        }
                        /* Link fallback */
                        .link-fallback {
                            background: #F3F4F6;
                            border-radius: 8px;
                            padding: 10px 14px;
                            margin-top: 12px;
                            font-size: 13px;
                            color: #6B7280;
                            word-break: break-all;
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
                                <p>{{preheader}}</p>
                            </div>
                            <div class="content">
                                {{content}}
                            </div>
                            <div class="footer">
                                <p>&copy; 2026 Mon Petit Atelier &mdash; Tous droits r&eacute;serv&eacute;s.</p>
                                <p>Cet email a &eacute;t&eacute; envoy&eacute; automatiquement, merci de ne pas y r&eacute;pondre.</p>
                            </div>
                        </div>
                    </div>
                </body>
                </html>
                """;
    }
}
