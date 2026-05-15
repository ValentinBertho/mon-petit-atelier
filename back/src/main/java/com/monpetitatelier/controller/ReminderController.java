package com.monpetitatelier.controller;

import com.monpetitatelier.service.ReminderService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/garages/{garageId}/reminders")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class ReminderController {

    private final ReminderService reminderService;

    @GetMapping("/preview")
    public ResponseEntity<List<ReminderService.ReminderItem>> preview(@PathVariable UUID garageId) {
        return ResponseEntity.ok(reminderService.preview(garageId));
    }

    @PostMapping("/dispatch")
    @Transactional
    public ResponseEntity<Map<String, Integer>> dispatch(@PathVariable UUID garageId) {
        int count = reminderService.dispatch(garageId);
        return ResponseEntity.ok(Map.of("sent", count));
    }
}
