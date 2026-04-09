package com.monpetitatelier.controller;

import com.monpetitatelier.security.UserPrincipal;
import com.monpetitatelier.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/support")
@RequiredArgsConstructor
public class SupportController {

    private final EmailService emailService;

    @PostMapping("/contact")
    public ResponseEntity<Map<String, String>> contact(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, String> request) {

        String subject = request.getOrDefault("subject", "(sans sujet)");
        String html = request.getOrDefault("html", "");
        String fullSubject = "[Support App] " + subject;

        emailService.sendEmail("valentin.bertho@gmail.com", fullSubject, html);

        return ResponseEntity.ok(Map.of("message", "Message envoyé"));
    }
}
