package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.PushSubscriptionRequest;
import com.monpetitatelier.entity.PushSubscription;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.repository.PushSubscriptionRepository;
import com.monpetitatelier.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Subscription;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.Security;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PushNotificationService {

    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final UserRepository userRepository;
    private final DemoSandboxGuard demoSandboxGuard;

    @Value("${app.push.vapid-public-key}")
    private String vapidPublicKey;

    @Value("${app.push.vapid-private-key}")
    private String vapidPrivateKey;

    @Value("${app.push.subject}")
    private String vapidSubject;

    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    @Transactional
    public void saveSubscription(UUID userId, PushSubscriptionRequest req) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return;

        // Remove existing subscription with same endpoint to avoid duplicates
        pushSubscriptionRepository.deleteByEndpoint(req.getEndpoint());

        PushSubscription sub = PushSubscription.builder()
                .user(user)
                .endpoint(req.getEndpoint())
                .p256dh(req.getP256dh())
                .authKey(req.getAuthKey())
                .build();
        pushSubscriptionRepository.save(sub);
    }

    @Transactional
    public void removeSubscription(String endpoint) {
        pushSubscriptionRepository.deleteByEndpoint(endpoint);
    }

    public void sendToGarageStaff(UUID garageId, String title, String body) {
        if (demoSandboxGuard.shouldSimulate(garageId)) return;
        List<PushSubscription> subscriptions = pushSubscriptionRepository.findByGarageId(garageId);
        if (subscriptions.isEmpty()) return;

        // Les clés VAPID n'ont plus de valeur par défaut : hors prod elles peuvent être absentes.
        // On sort proprement plutôt que de laisser PushService lever une exception à chaque envoi.
        if (vapidPublicKey == null || vapidPublicKey.isBlank()
                || vapidPrivateKey == null || vapidPrivateKey.isBlank()) {
            log.debug("[PUSH] Clés VAPID non configurées — notification push ignorée.");
            return;
        }

        // Angular ngsw-worker.js requires the "notification" wrapper to display browser notifications
        String payload = String.format(
                "{\"notification\":{\"title\":\"%s\",\"body\":\"%s\",\"icon\":\"/assets/images/logo.png\",\"badge\":\"/assets/images/logo.png\"}}",
                escapeJson(title), escapeJson(body)
        );

        try {
            PushService pushService = new PushService(vapidPublicKey, vapidPrivateKey, vapidSubject);
            for (PushSubscription sub : subscriptions) {
                try {
                    Subscription subscription = new Subscription(
                            sub.getEndpoint(),
                            new Subscription.Keys(sub.getP256dh(), sub.getAuthKey())
                    );
                    Notification notification = new Notification(subscription, payload);
                    pushService.send(notification);
                } catch (Exception e) {
                    log.warn("Push échoué pour endpoint={}: {}", sub.getEndpoint(), e.getMessage());
                    // Remove stale subscription
                    if (e.getMessage() != null && (e.getMessage().contains("410") || e.getMessage().contains("404"))) {
                        pushSubscriptionRepository.delete(sub);
                    }
                }
            }
        } catch (Exception e) {
            log.error("Erreur d'initialisation du PushService: {}", e.getMessage());
        }
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}
