package com.monpetitatelier.service.admin;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.AdminSetting;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.AdminSettingRepository;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.util.LogMask;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Alerte par e-mail à l'équipe quand les erreurs serveur s'emballent (seuil réglable sur 10 min)
 * ou qu'une tâche planifiée n'est pas passée. Une alerte par heure au plus : un incident qui dure
 * ne remplit pas la boîte.
 */
@Slf4j
@Service
public class ErrorAlertService {

    static final String ENABLED = "error_alert_enabled";
    static final String THRESHOLD = "error_alert_threshold";
    static final String LAST_SENT = "error_alert_last_sent";
    static final int WINDOW_MINUTES = 10;
    static final int MIN_HOURS_BETWEEN = 1;
    static final int DEFAULT_THRESHOLD = 10;

    private final AdminSettingRepository settings;
    private final JdbcTemplate jdbc;
    private final CockpitHealthService healthService;
    private final EmailService emailService;
    private final AppProperties appProperties;
    private final String adminNotificationEmail;

    public ErrorAlertService(AdminSettingRepository settings, JdbcTemplate jdbc, CockpitHealthService healthService,
                             EmailService emailService, AppProperties appProperties,
                             @Value("${app.admin.notification-email:}") String adminNotificationEmail) {
        this.settings = settings;
        this.jdbc = jdbc;
        this.healthService = healthService;
        this.emailService = emailService;
        this.appProperties = appProperties;
        this.adminNotificationEmail = adminNotificationEmail;
    }

    public Map<String, Object> settings() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enabled", enabled());
        m.put("threshold", threshold());
        m.put("windowMinutes", WINDOW_MINUTES);
        m.put("recipientConfigured", adminNotificationEmail != null && !adminNotificationEmail.isBlank());
        m.put("lastSentAt", lastSent());
        return m;
    }

    public Map<String, Object> update(Boolean enabled, Integer threshold) {
        if (threshold != null && (threshold < 1 || threshold > 1000)) {
            throw new BadRequestException("Le seuil doit être compris entre 1 et 1000.");
        }
        if (enabled != null) put(ENABLED, enabled.toString());
        if (threshold != null) put(THRESHOLD, threshold.toString());
        return settings();
    }

    /** Appelé toutes les 5 minutes. Renvoie vrai si une alerte est partie. */
    public boolean check(LocalDateTime now) {
        if (!enabled() || adminNotificationEmail == null || adminNotificationEmail.isBlank()) return false;
        LocalDateTime last = lastSent();
        if (last != null && last.isAfter(now.minusHours(MIN_HOURS_BETWEEN))) return false;

        List<String> reasons = new ArrayList<>();
        int threshold = threshold();
        try {
            List<Map<String, Object>> routes = jdbc.queryForList("""
                    SELECT http_method AS method, route, COUNT(*) AS n FROM server_errors WHERE created_at >= ?
                    AND (http_method IS NULL OR http_method <> ?)
                    GROUP BY http_method, route ORDER BY n DESC
                    """, Timestamp.valueOf(now.minusMinutes(WINDOW_MINUTES)), ServerErrorRecorder.TASK_METHOD);
            long total = routes.stream().mapToLong(r -> ((Number) r.get("n")).longValue()).sum();
            if (total >= threshold) {
                StringBuilder s = new StringBuilder("<p><b>" + total + " erreurs serveur</b> en " + WINDOW_MINUTES
                        + " minutes (seuil : " + threshold + ").</p><ul>");
                routes.stream().limit(5).forEach(r -> s.append("<li>")
                        .append(HtmlUtils.htmlEscape(Objects.toString(r.get("method"), ""))).append(' ')
                        .append(HtmlUtils.htmlEscape(Objects.toString(r.get("route"), "?")))
                        .append(" : ").append(r.get("n")).append("</li>"));
                reasons.add(s.append("</ul>").toString());
            }
        } catch (RuntimeException e) {
            log.warn("[ALERTE] Erreurs serveur illisibles : {}", e.getMessage());
        }
        // Une relance planifiée en échec alerte dès la première : un rappel qui échoue échoue tous
        // les jours, et personne ne le voit à l'écran.
        try {
            List<Map<String, Object>> tasks = jdbc.queryForList("""
                    SELECT route, COUNT(*) AS n FROM server_errors WHERE created_at >= ? AND http_method = ?
                    GROUP BY route ORDER BY n DESC
                    """, Timestamp.valueOf(now.minusMinutes(WINDOW_MINUTES)), ServerErrorRecorder.TASK_METHOD);
            if (!tasks.isEmpty()) {
                StringBuilder s = new StringBuilder("<p><b>Tâche planifiée en échec</b></p><ul>");
                tasks.stream().limit(5).forEach(r -> s.append("<li>")
                        .append(HtmlUtils.htmlEscape(Objects.toString(r.get("route"), "?")))
                        .append(" : ").append(r.get("n")).append(" échec(s)</li>"));
                reasons.add(s.append("</ul>").toString());
            }
        } catch (RuntimeException e) {
            log.warn("[ALERTE] Échecs de tâches illisibles : {}", e.getMessage());
        }
        try {
            List<ScheduledTaskMonitor.Result> late = healthService.lateTasks();
            if (!late.isEmpty()) {
                StringBuilder s = new StringBuilder("<p><b>Tâche planifiée en retard</b></p><ul>");
                late.forEach(r -> s.append("<li>").append(HtmlUtils.htmlEscape(r.task().label())).append("</li>"));
                reasons.add(s.append("</ul>").toString());
            }
        } catch (RuntimeException e) {
            log.warn("[ALERTE] Tâches planifiées illisibles : {}", e.getMessage());
        }
        if (reasons.isEmpty()) return false;

        put(LAST_SENT, now.toString());
        String html = String.join("", reasons)
                + "<p style=\"color:#6B7280\">Relevé du " + now.atZone(java.time.ZoneId.systemDefault())
                .withZoneSameInstant(java.time.ZoneId.of("Europe/Paris"))
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy à HH:mm"))
                + ". Prochaine alerte au plus tôt dans une heure.</p>"
                + "<p><a href=\"" + appProperties.getUrl() + "/admin/dashboard\">Ouvrir le cockpit</a></p>";
        try {
            emailService.sendEmail(adminNotificationEmail, "[Alerte] Mon Petit Atelier : incident en cours", html);
            return true;
        } catch (RuntimeException e) {
            log.warn("[ALERTE] Alerte non envoyée à {} : {}", LogMask.email(adminNotificationEmail), e.getMessage());
            return false;
        }
    }

    private boolean enabled() {
        return get(ENABLED).map(Boolean::parseBoolean).orElse(true);
    }

    private int threshold() {
        try {
            return get(THRESHOLD).map(Integer::parseInt).orElse(DEFAULT_THRESHOLD);
        } catch (NumberFormatException e) {
            return DEFAULT_THRESHOLD;
        }
    }

    private LocalDateTime lastSent() {
        try {
            return get(LAST_SENT).map(LocalDateTime::parse).orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Optional<String> get(String key) {
        return settings.findBySettingKey(key).map(AdminSetting::getSettingValue).filter(v -> !v.isBlank());
    }

    private void put(String key, String value) {
        AdminSetting s = settings.findBySettingKey(key).orElseGet(() -> AdminSetting.builder().settingKey(key).build());
        s.setSettingValue(value);
        settings.save(s);
    }
}
