package com.monpetitatelier.controller;

import com.monpetitatelier.security.UserPrincipal;
import com.monpetitatelier.service.NpsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/** Avis du gérant sur l'outil (question posée dans l'application, fermable). */
@RestController
@RequestMapping("/nps")
@RequiredArgsConstructor
@PreAuthorize("hasRole('GARAGE_OWNER')")
public class NpsController {

    private final NpsService npsService;

    @GetMapping("/prompt")
    public Map<String, Object> prompt(@AuthenticationPrincipal UserPrincipal principal) {
        return Map.of("show", npsService.shouldAsk(principal.getId(), principal.isImpersonated()));
    }

    /** Corps {@code {"score": 9, "comment": "…"}}. */
    @PostMapping
    public ResponseEntity<Void> answer(@AuthenticationPrincipal UserPrincipal principal,
                                       @RequestBody HashMap<String, Object> body) {
        Object raw = body == null ? null : body.get("score");
        Integer score;
        try {
            score = raw == null ? null : Integer.valueOf(raw.toString());
        } catch (NumberFormatException e) {
            score = null;
        }
        Object comment = body == null ? null : body.get("comment");
        npsService.answer(principal.getId(), principal.isImpersonated(), score, comment == null ? null : comment.toString());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/dismiss")
    public ResponseEntity<Void> dismiss(@AuthenticationPrincipal UserPrincipal principal) {
        npsService.dismiss(principal.getId(), principal.isImpersonated());
        return ResponseEntity.noContent().build();
    }
}
