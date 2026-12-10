package com.monpetitatelier.controller;

import com.monpetitatelier.entity.User;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.service.FeedbackService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Bouton « Signaler un bug / Poser une question » : le retour est gardé et l'équipe prévenue. */
@RestController
@RequestMapping("/support")
@RequiredArgsConstructor
public class SupportController {

    private final FeedbackService feedbackService;
    private final UserRepository userRepository;

    @PostMapping("/contact")
    public ResponseEntity<Map<String, String>> contact(@AuthenticationPrincipal UserDetails principal,
                                                       @RequestBody Map<String, String> request) {
        User user = userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", principal.getUsername()));
        feedbackService.submit(user, request.get("type"), request.get("subject"), request.get("message"), request.get("page"));
        return ResponseEntity.ok(Map.of("message", "Message envoyé"));
    }
}
