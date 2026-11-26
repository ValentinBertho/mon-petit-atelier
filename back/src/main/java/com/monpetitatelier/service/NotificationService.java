package com.monpetitatelier.service;

import com.monpetitatelier.entity.Notification;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;

    /** Active SSE connections keyed by userId. */
    private final ConcurrentHashMap<UUID, SseEmitter> emitters = new ConcurrentHashMap<>();

    /** Register a new SSE emitter for the given user. */
    public SseEmitter createEmitter(UUID userId) {
        // 5-minute timeout; client will reconnect
        SseEmitter emitter = new SseEmitter(300_000L);
        emitters.put(userId, emitter);
        emitter.onCompletion(() -> emitters.remove(userId));
        emitter.onTimeout(() -> emitters.remove(userId));
        emitter.onError(e -> emitters.remove(userId));
        return emitter;
    }

    @Transactional
    public Notification createNotification(Notification notification) {
        Notification saved = notificationRepository.save(notification);
        // Push real-time via SSE if user is connected
        if (saved.getUser() != null) {
            SseEmitter emitter = emitters.get(saved.getUser().getId());
            if (emitter != null) {
                try {
                    emitter.send(SseEmitter.event()
                            .name("notification")
                            .data(ssePayload(saved)));
                } catch (IOException e) {
                    emitters.remove(saved.getUser().getId());
                }
            }
        }
        return saved;
    }

    private static java.util.Map<String, Object> ssePayload(Notification saved) {
        java.util.Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("id", saved.getId().toString());
        data.put("type", saved.getType().name());
        data.put("title", saved.getTitle());
        data.put("message", saved.getMessage());
        if (saved.getLinkType() != null && saved.getLinkId() != null) {
            data.put("linkType", saved.getLinkType());
            data.put("linkId", saved.getLinkId().toString());
        }
        return data;
    }

    public List<Notification> getUserNotifications(UUID userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<Notification> getUnreadNotifications(UUID userId) {
        return notificationRepository.findByUserIdAndReadFalseOrderByCreatedAtDesc(userId);
    }

    @Transactional
    /**
     * @param userId propriétaire attendu — sans ce contrôle, tout utilisateur authentifié pouvait
     *               marquer lue la notification de n'importe qui.
     */
    public void markAsRead(UUID notificationId, UUID userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", notificationId));
        if (notification.getUser() == null || !notification.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Notification", "id", notificationId);
        }
        notification.setRead(true);
        notificationRepository.save(notification);
    }

    @Transactional
    public void markAllAsRead(UUID userId) {
        notificationRepository.markAllAsReadByUserId(userId);
    }

    public long getUnreadCount(UUID userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }
}
