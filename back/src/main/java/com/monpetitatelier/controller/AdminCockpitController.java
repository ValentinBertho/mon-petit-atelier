package com.monpetitatelier.controller;

import com.monpetitatelier.security.UserPrincipal;
import com.monpetitatelier.service.admin.CockpitHealthService;
import com.monpetitatelier.service.admin.CockpitKpiService;
import com.monpetitatelier.service.admin.CockpitSignalService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cockpit de l'admin : un appel par bloc, pour qu'un bloc en erreur n'emporte pas les autres.
 */
@RestController
@RequestMapping("/admin/cockpit")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminCockpitController {

    private final CockpitHealthService healthService;
    private final CockpitKpiService kpiService;
    private final CockpitSignalService signalService;

    @GetMapping("/health")
    public List<Map<String, Object>> health() {
        return healthService.health();
    }

    @GetMapping("/kpis")
    public List<Map<String, Object>> kpis() {
        return kpiService.indicators();
    }

    /** Corps {@code {"target": 12}} ; {@code null} retire la cible. */
    @PutMapping("/kpis/{key}/target")
    public ResponseEntity<Void> setTarget(@PathVariable String key, @RequestBody HashMap<String, Object> body,
                                          @AuthenticationPrincipal UserPrincipal principal) {
        Object raw = body == null ? null : body.get("target");
        BigDecimal value = raw == null ? null : new BigDecimal(raw.toString());
        kpiService.setTarget(key, value, principal == null ? null : principal.getEmail());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/signals")
    public Map<String, Object> signals() {
        return signalService.signals();
    }

    @GetMapping("/feed")
    public List<Map<String, Object>> feed(@RequestParam(defaultValue = "48") int hours,
                                          @RequestParam(required = false) String category) {
        return signalService.feed(Math.max(1, Math.min(hours, 168)), category);
    }
}
