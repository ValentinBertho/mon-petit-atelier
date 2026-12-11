package com.monpetitatelier.controller;

import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.NpsService;
import com.monpetitatelier.service.admin.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Croissance et robustesse (lot 3 du hub admin). Une route par bloc de la page « Croissance » :
 * chaque bloc se charge et échoue seul.
 */
@RestController
@RequestMapping("/admin/growth")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminGrowthController {

    private final GrowthService growthService;
    private final NpsService npsService;
    private final AppVersionService appVersionService;
    private final KpiHistoryService kpiHistoryService;
    private final FollowUpAutomationService followUpAutomationService;
    private final ErrorAlertService errorAlertService;
    private final AuditLogService auditLogService;

    @GetMapping("/origins")
    public Map<String, Object> origins() {
        return growthService.origins();
    }

    @GetMapping("/trials")
    public Map<String, Object> trials() {
        return growthService.trials();
    }

    @GetMapping("/nps")
    public Map<String, Object> nps(@RequestParam(defaultValue = "365") int days) {
        return npsService.summary(Math.max(7, Math.min(days, 730)));
    }

    @GetMapping("/versions")
    public Map<String, Object> versions() {
        return appVersionService.summary();
    }

    @GetMapping("/history")
    public Map<String, Object> history() {
        return kpiHistoryService.history();
    }

    @GetMapping(value = "/history.csv")
    public ResponseEntity<byte[]> historyCsv() {
        byte[] body = kpiHistoryService.csv().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"historique-hebdomadaire-" + LocalDate.now() + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    @GetMapping("/follow-up-rules")
    public List<Map<String, Object>> followUpRules() {
        return followUpAutomationService.rules();
    }

    @PutMapping("/follow-up-rules/{ruleKey}")
    public List<Map<String, Object>> updateFollowUpRule(@PathVariable String ruleKey, @RequestBody Map<String, Object> body,
                                                        @AuthenticationPrincipal UserDetails principal) {
        Boolean enabled = body.get("enabled") instanceof Boolean b ? b : null;
        String templateKey = body.get("templateKey") instanceof String s && !s.isBlank() ? s : null;
        followUpAutomationService.updateRule(ruleKey, enabled, templateKey, principal.getUsername());
        auditLogService.logCurrentUser("ADMIN:FOLLOW_UP_RULE_CHANGED", "AdminFollowUpRule", ruleKey,
                (enabled == null ? "" : (enabled ? "activée" : "coupée"))
                        + (templateKey == null ? "" : " · modèle " + templateKey));
        return followUpAutomationService.rules();
    }

    @GetMapping("/follow-up-sends")
    public List<Map<String, Object>> followUpSends() {
        return followUpAutomationService.journal();
    }

    @GetMapping("/alert-settings")
    public Map<String, Object> alertSettings() {
        return errorAlertService.settings();
    }

    @PutMapping("/alert-settings")
    public Map<String, Object> updateAlertSettings(@RequestBody Map<String, Object> body) {
        Boolean enabled = body.get("enabled") instanceof Boolean b ? b : null;
        Integer threshold = body.get("threshold") instanceof Number n ? n.intValue() : null;
        Map<String, Object> result = errorAlertService.update(enabled, threshold);
        auditLogService.logCurrentUser("ADMIN:ALERT_SETTINGS_CHANGED", "AdminSetting", "error_alert",
                "activée=" + result.get("enabled") + " · seuil=" + result.get("threshold"));
        return result;
    }
}
