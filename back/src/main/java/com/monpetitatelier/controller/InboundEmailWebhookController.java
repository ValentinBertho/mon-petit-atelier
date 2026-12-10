package com.monpetitatelier.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.monpetitatelier.config.AdminInboxProperties;
import com.monpetitatelier.config.MailProperties;
import com.monpetitatelier.service.AdminInboxService;
import com.monpetitatelier.util.WebhookSignature;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Webhook Resend « email.received » : une réponse à la messagerie admin est arrivée.
 * Signature Svix obligatoire ; le webhook ne porte pas le corps du message, relu ensuite
 * par {@code GET /emails/receiving/{id}}.
 */
@RestController
@RequestMapping("/public/webhooks/resend")
@RequiredArgsConstructor
@Slf4j
public class InboundEmailWebhookController {

    private final AdminInboxService inboxService;
    private final AdminInboxProperties inboxProperties;
    private final MailProperties mailProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @PostMapping("/inbound")
    public ResponseEntity<Void> inbound(@RequestHeader(value = "svix-id", required = false) String id,
                                        @RequestHeader(value = "svix-timestamp", required = false) String timestamp,
                                        @RequestHeader(value = "svix-signature", required = false) String signature,
                                        @RequestBody String body) throws Exception {
        if (!WebhookSignature.isValid(inboxProperties.getWebhookSecret(), id, timestamp, signature, body,
                System.currentTimeMillis() / 1000)) {
            log.warn("[INBOX] Webhook refusé : signature absente ou invalide");
            return ResponseEntity.status(401).build();
        }
        JsonNode event = objectMapper.readTree(body);
        if (!"email.received".equals(event.path("type").asText())) {
            return ResponseEntity.ok().build();
        }
        JsonNode data = event.path("data");
        String emailId = data.path("email_id").asText(null);
        if (emailId == null) {
            return ResponseEntity.badRequest().build();
        }
        JsonNode full = fetchReceivedEmail(emailId);
        if (full == null) {
            // Resend rejoue le webhook en cas d'échec : on réessaiera plus tard.
            return ResponseEntity.status(503).build();
        }

        List<String> recipients = new ArrayList<>();
        for (String field : List.of("to", "cc", "received_for")) {
            data.path(field).forEach(n -> recipients.add(n.asText()));
            full.path(field).forEach(n -> recipients.add(n.asText()));
        }
        List<String> attachments = new ArrayList<>();
        full.path("attachments").forEach(a -> attachments.add(a.path("filename").asText("pièce jointe")));
        String from = full.path("headers").path("from").asText(null);
        if (from == null || from.isBlank()) {
            from = data.path("from").asText(full.path("from").asText(null));
        }

        inboxService.receive(AdminInboxService.InboundEmail.builder()
                .providerId(emailId)
                .from(from)
                .recipients(recipients)
                .subject(full.path("subject").asText(data.path("subject").asText(null)))
                .text(full.path("text").isNull() ? null : full.path("text").asText(null))
                .html(full.path("html").isNull() ? null : full.path("html").asText(null))
                .attachmentNames(attachments)
                .build());
        return ResponseEntity.ok().build();
    }

    private JsonNode fetchReceivedEmail(String emailId) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(mailProperties.getResendBaseUrl() + "/emails/receiving/"
                            + java.net.URLEncoder.encode(emailId, StandardCharsets.UTF_8)))
                    .header("Authorization", "Bearer " + mailProperties.getResendApiKey())
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return objectMapper.readTree(response.body());
            }
            log.error("[INBOX] Lecture de l'e-mail reçu refusée par Resend (HTTP {})", response.statusCode());
        } catch (Exception e) {
            log.error("[INBOX] Lecture de l'e-mail reçu impossible : {}", e.getMessage());
        }
        return null;
    }
}
