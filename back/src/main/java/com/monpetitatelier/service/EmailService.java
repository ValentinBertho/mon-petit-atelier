package com.monpetitatelier.service;

import com.monpetitatelier.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.monpetitatelier.config.MailProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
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
import java.util.LinkedHashMap;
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
        if (!mailProperties.isEnabled()) {
            logEmail(to, subject, htmlContent);
            return;
        }

        String provider = mailProperties.getProvider() != null ? mailProperties.getProvider().toLowerCase() : "smtp";
        if ("resend".equals(provider)) {
            sendWithResend(to, subject, htmlContent);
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

    private void sendWithResend(String to, String subject, String htmlContent) {
        try {
            if (mailProperties.getResendApiKey() == null || mailProperties.getResendApiKey().isBlank()) {
                log.warn("Resend provider configured but RESEND_API_KEY is missing. Falling back to log-only mode.");
                logEmail(to, subject, htmlContent);
                return;
            }

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("from", buildFromAddress());
            payload.put("to", java.util.List.of(to));
            payload.put("subject", subject);
            payload.put("html", htmlContent);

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
                        <p>Bonjour %s,</p>
                        <p>Ceci est un rappel : vous avez un rendez-vous <strong>demain</strong> chez <strong>%s</strong>.</p>
                        <div style="background-color:#f8f9fa;padding:20px;border-radius:8px;margin:20px 0;">
                            <p style="margin:10px 0;"><strong>Date :</strong> %s</p>
                            <p style="margin:10px 0;"><strong>Prestation :</strong> %s</p>
                        </div>
                        <p>En cas d'empêchement, pensez à annuler votre rendez-vous depuis votre espace client.</p>
                        <table role="presentation" border="0" cellpadding="0" cellspacing="0" style="margin:30px 0;">
                            <tr>
                                <td style="border-radius:4px;background-color:#007bff;">
                                    <a href="%s/mon-espace/appointments" target="_blank"
                                       style="display:inline-block;padding:16px 36px;font-size:16px;color:#ffffff;text-decoration:none;border-radius:4px;">
                                        Gérer mon rendez-vous
                                    </a>
                                </td>
                            </tr>
                        </table>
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
                        <p>Bonjour %s,</p>
                        <p>Une nouvelle facture a été émise par <strong>%s</strong>.</p>
                        <div style="background-color:#f8f9fa;padding:20px;border-radius:8px;margin:20px 0;">
                            <p style="margin:10px 0;"><strong>Numéro :</strong> %s</p>
                            <p style="margin:10px 0;"><strong>Montant TTC :</strong> %s €</p>
                            <p style="margin:10px 0;"><strong>Échéance :</strong> %s</p>
                        </div>
                        <p>Retrouvez et téléchargez votre facture depuis votre espace client :</p>
                        <table role="presentation" border="0" cellpadding="0" cellspacing="0" style="margin:30px 0;">
                            <tr>
                                <td style="border-radius:4px;background-color:#007bff;">
                                    <a href="%s/mon-espace/invoices" target="_blank"
                                       style="display:inline-block;padding:16px 36px;font-size:16px;color:#ffffff;text-decoration:none;border-radius:4px;">
                                        Voir ma facture
                                    </a>
                                </td>
                            </tr>
                        </table>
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
                        <p>Bonjour %s,</p>
                        <p>Le statut de votre ordre de réparation a été mis à jour par <strong>%s</strong>.</p>
                        <div style="background-color:#f8f9fa;padding:20px;border-radius:8px;margin:20px 0;">
                            <p style="margin:10px 0;"><strong>Référence :</strong> %s</p>
                            <p style="margin:10px 0;"><strong>Nouveau statut :</strong>
                                <strong style="color:#007bff;">%s</strong>
                            </p>
                        </div>
                        <p>Suivez l'avancement depuis votre espace client :</p>
                        <table role="presentation" border="0" cellpadding="0" cellspacing="0" style="margin:30px 0;">
                            <tr>
                                <td style="border-radius:4px;background-color:#007bff;">
                                    <a href="%s/mon-espace/repair-orders" target="_blank"
                                       style="display:inline-block;padding:16px 36px;font-size:16px;color:#ffffff;text-decoration:none;border-radius:4px;">
                                        Suivre mon véhicule
                                    </a>
                                </td>
                            </tr>
                        </table>
                        """, firstName, garageName, orderNumber, statusLabel, appProperties.getUrl()));
        sendEmail(to, subject, htmlContent);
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
                        <p>Bonjour %s,</p>
                        <p>Votre devis émis par <strong>%s</strong> expire dans <strong>%d jour(s)</strong>.</p>
                        <div style="background-color:#fff3cd;border:1px solid #ffc107;padding:20px;border-radius:8px;margin:20px 0;">
                            <p style="margin:10px 0;"><strong>Numéro :</strong> %s</p>
                            <p style="margin:10px 0;"><strong>Montant TTC :</strong> %s €</p>
                            <p style="margin:10px 0;"><strong>Valide jusqu'au :</strong> %s</p>
                        </div>
                        <p>Connectez-vous à votre espace client pour l'accepter ou le refuser :</p>
                        <table role="presentation" border="0" cellpadding="0" cellspacing="0" style="margin:30px 0;">
                            <tr>
                                <td style="border-radius:4px;background-color:#007bff;">
                                    <a href="%s/mon-espace/quotes" target="_blank"
                                       style="display:inline-block;padding:16px 36px;font-size:16px;color:#ffffff;text-decoration:none;border-radius:4px;">
                                        Voir mon devis
                                    </a>
                                </td>
                            </tr>
                        </table>
                        """, firstName, garageName, daysLeft, quoteNumber, totalTtc, expiryDate, appProperties.getUrl()));
        sendEmail(to, subject, htmlContent);
    }

    private String buildFirstConnectionEmail(String firstName, String resetLink) {
        return getEmailTemplate()
                .replace("{{title}}", "Bienvenue chez Mon Petit Atelier")
                .replace("{{preheader}}", "Définissez votre mot de passe pour accéder à votre compte")
                .replace("{{content}}", String.format("""
                        <p>Bonjour %s,</p>
                        <p>Bienvenue chez Mon Petit Atelier ! Un compte a été créé pour vous.</p>
                        <p>Pour commencer à utiliser votre compte et gérer vos rendez-vous, veuillez définir votre mot de passe en cliquant sur le bouton ci-dessous :</p>
                        <table role="presentation" border="0" cellpadding="0" cellspacing="0" style="margin: 30px 0;">
                            <tr>
                                <td style="border-radius: 4px; background-color: #007bff;">
                                    <a href="%s" target="_blank" style="display: inline-block; padding: 16px 36px; font-size: 16px; color: #ffffff; text-decoration: none; border-radius: 4px;">
                                        Définir mon mot de passe
                                    </a>
                                </td>
                            </tr>
                        </table>
                        <p>Si le bouton ne fonctionne pas, copiez et collez ce lien dans votre navigateur :</p>
                        <p style="color: #007bff; word-break: break-all;">%s</p>
                        <p><strong>Ce lien est valable pendant 24 heures.</strong></p>
                        <p>Si vous n'avez pas demandé cette création de compte, vous pouvez ignorer cet email.</p>
                        """, firstName, resetLink, resetLink));
    }

    private String buildPasswordResetEmail(String firstName, String resetLink) {
        return getEmailTemplate()
                .replace("{{title}}", "Réinitialisation de votre mot de passe")
                .replace("{{preheader}}", "Réinitialisez votre mot de passe")
                .replace("{{content}}", String.format("""
                        <p>Bonjour %s,</p>
                        <p>Vous avez demandé à réinitialiser votre mot de passe.</p>
                        <p>Cliquez sur le bouton ci-dessous pour créer un nouveau mot de passe :</p>
                        <table role="presentation" border="0" cellpadding="0" cellspacing="0" style="margin: 30px 0;">
                            <tr>
                                <td style="border-radius: 4px; background-color: #007bff;">
                                    <a href="%s" target="_blank" style="display: inline-block; padding: 16px 36px; font-size: 16px; color: #ffffff; text-decoration: none; border-radius: 4px;">
                                        Réinitialiser mon mot de passe
                                    </a>
                                </td>
                            </tr>
                        </table>
                        <p>Si le bouton ne fonctionne pas, copiez et collez ce lien dans votre navigateur :</p>
                        <p style="color: #007bff; word-break: break-all;">%s</p>
                        <p><strong>Ce lien est valable pendant 1 heure.</strong></p>
                        <p>Si vous n'avez pas demandé cette réinitialisation, vous pouvez ignorer cet email en toute sécurité.</p>
                        """, firstName, resetLink, resetLink));
    }

    private String buildAppointmentConfirmationEmail(String firstName, String garageName,
                                                      String appointmentDate, String serviceName) {
        return getEmailTemplate()
                .replace("{{title}}", "Confirmation de votre rendez-vous")
                .replace("{{preheader}}", "Votre rendez-vous a été confirmé")
                .replace("{{content}}", String.format("""
                        <p>Bonjour %s,</p>
                        <p>Votre rendez-vous a été confirmé avec succès !</p>
                        <div style="background-color: #f8f9fa; padding: 20px; border-radius: 8px; margin: 20px 0;">
                            <p style="margin: 10px 0;"><strong>Garage :</strong> %s</p>
                            <p style="margin: 10px 0;"><strong>Date :</strong> %s</p>
                            <p style="margin: 10px 0;"><strong>Service :</strong> %s</p>
                        </div>
                        <p>Vous pouvez gérer votre rendez-vous depuis votre espace client :</p>
                        <table role="presentation" border="0" cellpadding="0" cellspacing="0" style="margin: 30px 0;">
                            <tr>
                                <td style="border-radius: 4px; background-color: #007bff;">
                                    <a href="%s/mon-espace" target="_blank" style="display: inline-block; padding: 16px 36px; font-size: 16px; color: #ffffff; text-decoration: none; border-radius: 4px;">
                                        Voir mon rendez-vous
                                    </a>
                                </td>
                            </tr>
                        </table>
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
                        body {
                            margin: 0;
                            padding: 0;
                            font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif;
                            line-height: 1.6;
                            color: #333333;
                            background-color: #f4f4f4;
                        }
                        .email-container {
                            max-width: 600px;
                            margin: 0 auto;
                            background-color: #ffffff;
                        }
                        .header {
                            background-color: #007bff;
                            padding: 30px;
                            text-align: center;
                        }
                        .header h1 {
                            margin: 0;
                            color: #ffffff;
                            font-size: 24px;
                        }
                        .content {
                            padding: 40px 30px;
                        }
                        .footer {
                            background-color: #f8f9fa;
                            padding: 20px 30px;
                            text-align: center;
                            font-size: 12px;
                            color: #6c757d;
                        }
                        a {
                            color: #007bff;
                        }
                    </style>
                </head>
                <body>
                    <div class="email-container">
                        <div class="header">
                            <h1>Mon Petit Atelier</h1>
                        </div>
                        <div class="content">
                            {{content}}
                        </div>
                        <div class="footer">
                            <p>&copy; 2026 Mon Petit Atelier. Tous droits réservés.</p>
                            <p>Cet email a été envoyé automatiquement, merci de ne pas y répondre.</p>
                        </div>
                    </div>
                </body>
                </html>
                """;
    }
}
