package com.monpetitatelier.repository;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.ServerError;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.admin.CockpitHealthService;
import com.monpetitatelier.service.admin.ErrorAlertService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Alerte d'incident lue en base : la requête sur server_errors tourne sur le vrai schéma. */
@JpaSliceTest
@Import(ErrorAlertService.class)
@TestPropertySource(properties = "app.admin.notification-email=equipe@test.fr")
class ErrorAlertQueryTest {

    @Autowired private EntityManager em;
    @Autowired private ErrorAlertService service;
    @MockBean private CockpitHealthService healthService;
    @MockBean private EmailService emailService;
    @MockBean private AppProperties appProperties;

    @Test
    @DisplayName("Dix erreurs en dix minutes : une alerte avec la route en modèle")
    void alertFromDatabase() {
        when(healthService.lateTasks()).thenReturn(List.of());
        for (int i = 0; i < 10; i++) {
            em.persist(ServerError.builder().statusCode(500).httpMethod("POST")
                    .route("/garages/{id}/quotes").exceptionType("NullPointerException").build());
        }
        em.flush();

        assertThat(service.check(LocalDateTime.now().plusSeconds(1))).isTrue();
        verify(emailService).sendEmail(eq("equipe@test.fr"), anyString(), contains("POST /garages/{id}/quotes : 10"));
    }
}
