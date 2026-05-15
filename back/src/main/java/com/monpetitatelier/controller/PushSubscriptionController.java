package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.PushSubscriptionRequest;
import com.monpetitatelier.security.UserPrincipal;
import com.monpetitatelier.service.PushNotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/garages/{garageId}/push-subscriptions")
@RequiredArgsConstructor
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class PushSubscriptionController {

    private final PushNotificationService pushNotificationService;

    @PostMapping
    public ResponseEntity<Map<String, String>> subscribe(
            @PathVariable UUID garageId,
            @Valid @RequestBody PushSubscriptionRequest request,
            @AuthenticationPrincipal UserPrincipal userDetails) {
        pushNotificationService.saveSubscription(userDetails.getId(), request);
        return ResponseEntity.ok(Map.of("status", "subscribed"));
    }

    @DeleteMapping
    public ResponseEntity<Void> unsubscribe(
            @PathVariable UUID garageId,
            @RequestBody Map<String, String> body) {
        String endpoint = body.get("endpoint");
        if (endpoint != null) {
            pushNotificationService.removeSubscription(endpoint);
        }
        return ResponseEntity.noContent().build();
    }
}
