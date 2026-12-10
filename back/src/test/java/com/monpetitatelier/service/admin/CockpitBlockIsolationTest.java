package com.monpetitatelier.service.admin;

import com.monpetitatelier.repository.AdminKpiTargetRepository;
import com.monpetitatelier.service.AdminInboxService;
import com.monpetitatelier.service.GeocodingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Règle du cockpit : un élément qui ne peut pas être calculé le dit, il n'affiche pas un zéro, et
 * il n'emporte pas les autres.
 */
class CockpitBlockIsolationTest {

    @Test
    @DisplayName("Un indicateur en échec porte une erreur et pas de valeur ; les autres se calculent")
    void failingIndicatorDoesNotHideTheOthers() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        CockpitScope scope = mock(CockpitScope.class);
        when(scope.excludedGarageIds()).thenReturn(Set.of());
        AdminKpiTargetRepository targets = mock(AdminKpiTargetRepository.class);
        doThrow(new DataAccessResourceFailureException("table absente"))
                .when(jdbc).query(contains("server_errors"), any(RowCallbackHandler.class), any(Object.class));

        List<Map<String, Object>> kpis = new CockpitKpiService(jdbc, scope, targets).indicators();

        Map<String, Object> errors = kpis.stream().filter(k -> "server_errors".equals(k.get("key"))).findFirst().orElseThrow();
        assertThat(errors.get("error")).isEqualTo("Indicateur indisponible");
        assertThat(errors).doesNotContainKey("value");
        assertThat(kpis).filteredOn(k -> !"server_errors".equals(k.get("key")))
                .allSatisfy(k -> {
                    assertThat(k.get("error")).isNull();
                    assertThat(k.get("value")).isEqualTo(0.0);
                });
    }

    @Test
    @DisplayName("Une vérification de santé impossible est « inconnue », pas verte")
    void failingHealthCheckIsUnknown() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT 1", Integer.class)).thenReturn(1);
        doThrow(new DataAccessResourceFailureException("shedlock illisible"))
                .when(jdbc).query(contains("shedlock"), any(RowCallbackHandler.class));
        CockpitHealthService health = new CockpitHealthService(jdbc, mock(AdminInboxService.class),
                mock(GeocodingService.class), mock(CockpitScope.class), "0 7/15 * * * *");

        List<Map<String, Object>> items = health.health();

        Map<String, Object> api = items.stream().filter(i -> "api".equals(i.get("key"))).findFirst().orElseThrow();
        Map<String, Object> tasks = items.stream().filter(i -> "tasks".equals(i.get("key"))).findFirst().orElseThrow();
        assertThat(api.get("status")).isEqualTo("ok");
        assertThat(tasks.get("status")).isEqualTo("unknown");
        assertThat(tasks.get("summary")).isEqualTo("Vérification impossible");
    }
}
