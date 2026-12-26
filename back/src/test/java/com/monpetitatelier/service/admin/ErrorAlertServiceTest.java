package com.monpetitatelier.service.admin;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.AdminSetting;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.AdminSettingRepository;
import com.monpetitatelier.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Alerte d'incident : au seuil, une par heure au plus, route en modèle seulement. */
class ErrorAlertServiceTest {

    private final Map<String, AdminSetting> settings = new HashMap<>();
    private JdbcTemplate jdbc;
    private CockpitHealthService health;
    private EmailService email;
    private ErrorAlertService service;

    @BeforeEach
    void setUp() {
        AdminSettingRepository repo = mock(AdminSettingRepository.class);
        when(repo.findBySettingKey(anyString())).thenAnswer(i -> Optional.ofNullable(settings.get(i.<String>getArgument(0))));
        when(repo.save(any())).thenAnswer(i -> {
            AdminSetting s = i.getArgument(0);
            settings.put(s.getSettingKey(), s);
            return s;
        });
        jdbc = mock(JdbcTemplate.class);
        health = mock(CockpitHealthService.class);
        when(health.lateTasks()).thenReturn(List.of());
        email = mock(EmailService.class);
        AppProperties props = mock(AppProperties.class);
        when(props.getUrl()).thenReturn("https://app.test");
        service = new ErrorAlertService(repo, jdbc, health, email, props, "equipe@test.fr");
        service.update(true, 5);
    }

    private void errors(long n) {
        Map<String, Object> row = new HashMap<>();
        row.put("method", "GET");
        row.put("route", "/garages/{id}/invoices");
        row.put("n", n);
        when(jdbc.queryForList(contains("http_method <> ?"), any(Object[].class))).thenReturn(List.of(row));
        when(jdbc.queryForList(contains("http_method = ?"), any(Object[].class))).thenReturn(List.of());
    }

    @Test
    @DisplayName("Sous le seuil, rien ; au seuil, un e-mail, puis plus rien pendant une heure")
    void thresholdAndHourlyCap() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 11, 10, 0);
        errors(4);
        assertThat(service.check(now)).isFalse();
        errors(5);
        assertThat(service.check(now)).isTrue();
        verify(email).sendEmail(eq("equipe@test.fr"), contains("incident"), contains("/garages/{id}/invoices"));
        assertThat(service.check(now.plus(Duration.ofMinutes(30)))).isFalse();
        assertThat(service.check(now.plus(Duration.ofMinutes(65)))).isTrue();
        verify(email, times(2)).sendEmail(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Une tâche en retard déclenche l'alerte ; coupée, rien ne part")
    void lateTaskAndDisabled() {
        errors(0);
        when(health.lateTasks()).thenReturn(List.of(new ScheduledTaskMonitor.Result(
                ScheduledTaskMonitor.Task.cron("purgeOldLogs", "Purge des journaux", "0 0 2 * * *"),
                ScheduledTaskMonitor.State.LATE, null, null)));
        service.update(false, null);
        assertThat(service.check(LocalDateTime.now())).isFalse();
        service.update(true, null);
        assertThat(service.check(LocalDateTime.now())).isTrue();
        verify(email).sendEmail(anyString(), anyString(), contains("Purge des journaux"));
    }

    @Test
    @DisplayName("Le seuil reste entre 1 et 1000")
    void thresholdBounds() {
        assertThatThrownBy(() -> service.update(null, 0)).isInstanceOf(BadRequestException.class);
        assertThat(service.update(null, 20).get("threshold")).isEqualTo(20);
    }
}
