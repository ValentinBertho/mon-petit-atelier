package com.monpetitatelier.controller;

import com.monpetitatelier.entity.WorkshopCreationRequest;
import com.monpetitatelier.repository.WorkshopCreationRequestRepository;
import com.monpetitatelier.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Une demande d'ouverture d'atelier ne passe plus inaperçue : accusé au garagiste, alerte à l'équipe. */
@ExtendWith(MockitoExtension.class)
class WorkshopRequestNotificationTest {

    @Mock private WorkshopCreationRequestRepository workshopCreationRequestRepository;
    @Mock private EmailService emailService;

    @InjectMocks private PublicController publicController;

    private final Map<String, String> form = Map.of(
            "workshopName", "Cycles du Port",
            "contactFirstName", "Jeanne",
            "contactLastName", "Roue",
            "email", "jeanne@example.com",
            "phone", "0612345678",
            "city", "Lorient");

    @BeforeEach
    void setUp() {
        when(workshopCreationRequestRepository.save(any())).thenAnswer(i -> {
            WorkshopCreationRequest r = i.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });
    }

    @Test
    void theApplicantAndTheTeamAreBothEmailed() {
        ReflectionTestUtils.setField(publicController, "adminNotificationEmail", "equipe@example.com");

        assertThat(publicController.createWorkshopRequest(form).getStatusCode().value()).isEqualTo(201);

        verify(emailService).sendWorkshopRequestReceivedEmail("jeanne@example.com", "Jeanne", "Cycles du Port");
        verify(emailService).sendWorkshopRequestAdminNotification(eq("equipe@example.com"), eq("Cycles du Port"),
                eq("Atelier automobile"), eq("Jeanne Roue"), eq("jeanne@example.com"), eq("0612345678"), eq("Lorient"),
                eq(""), any(UUID.class), eq("Jeanne"));
    }

    @Test
    void aFailedEmailDoesNotLoseTheRequest() {
        ReflectionTestUtils.setField(publicController, "adminNotificationEmail", "equipe@example.com");
        doThrow(new RuntimeException("Resend indisponible"))
                .when(emailService).sendWorkshopRequestReceivedEmail(anyString(), anyString(), anyString());

        assertThat(publicController.createWorkshopRequest(form).getStatusCode().value()).isEqualTo(201);
        verify(emailService).sendWorkshopRequestAdminNotification(anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyString(), anyString(), any(), any());
    }

    @Test
    void noTeamAlertWithoutAnAddress() {
        ReflectionTestUtils.setField(publicController, "adminNotificationEmail", "");

        publicController.createWorkshopRequest(form);

        verify(emailService).sendWorkshopRequestReceivedEmail(anyString(), anyString(), anyString());
        verify(emailService, never()).sendWorkshopRequestAdminNotification(anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), anyString(), anyString(), any(), any());
    }
}
