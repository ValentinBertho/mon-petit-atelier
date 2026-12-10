package com.monpetitatelier.controller;

import com.monpetitatelier.entity.WorkshopCreationRequest;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.repository.WorkshopCreationRequestRepository;
import com.monpetitatelier.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Formulaire public de demande d'atelier : type d'atelier, contrôles des champs, anti-robot. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WorkshopRequestFormTest {

    @Mock private WorkshopCreationRequestRepository workshopCreationRequestRepository;
    @Mock private EmailService emailService;

    @InjectMocks private PublicController publicController;

    private Map<String, String> form;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(publicController, "adminNotificationEmail", "equipe@example.com");
        form = new HashMap<>(Map.of(
                "workshopName", "Cycles du Port",
                "contactFirstName", "Jeanne",
                "contactLastName", "Roue",
                "email", "jeanne@example.com",
                "website", "",
                "fillMs", "45000"));
        when(workshopCreationRequestRepository.save(any())).thenAnswer(i -> {
            WorkshopCreationRequest r = i.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });
    }

    @Test
    void theChosenWorkshopTypeIsKept() {
        form.put("garageType", "CYCLE");

        assertThat(publicController.createWorkshopRequest(form).getStatusCode().value()).isEqualTo(201);

        ArgumentCaptor<WorkshopCreationRequest> saved = ArgumentCaptor.forClass(WorkshopCreationRequest.class);
        verify(workshopCreationRequestRepository).save(saved.capture());
        assertThat(saved.getValue().getGarageType()).isEqualTo(GarageType.CYCLE);
        verify(emailService).sendWorkshopRequestAdminNotification(eq("equipe@example.com"), eq("Cycles du Port"),
                eq("Atelier vélo"), anyString(), anyString(), any(), any(), any(), any(), any());
    }

    @Test
    void noTypeMeansACarGarage() {
        publicController.createWorkshopRequest(form);

        ArgumentCaptor<WorkshopCreationRequest> saved = ArgumentCaptor.forClass(WorkshopCreationRequest.class);
        verify(workshopCreationRequestRepository).save(saved.capture());
        assertThat(saved.getValue().getGarageType()).isEqualTo(GarageType.AUTO);
    }

    @Test
    void anUnknownTypeOrABadAddressIsRefused() {
        form.put("garageType", "BATEAU");
        assertThat(publicController.createWorkshopRequest(form).getStatusCode().value()).isEqualTo(400);

        form.put("garageType", "AUTO");
        form.put("email", "pas-une-adresse");
        assertThat(publicController.createWorkshopRequest(form).getStatusCode().value()).isEqualTo(400);

        verify(workshopCreationRequestRepository, never()).save(any());
    }

    @Test
    void aFilledTrapFieldIsAnsweredButNeitherSavedNorEmailed() {
        form.put("website", "https://spam.example");

        assertThat(publicController.createWorkshopRequest(form).getStatusCode().value()).isEqualTo(201);

        verify(workshopCreationRequestRepository, never()).save(any());
        verifyNoInteractions(emailService);
    }

    @Test
    void aFormSentTooFastIsIgnored() {
        form.put("fillMs", "800");

        assertThat(publicController.createWorkshopRequest(form).getStatusCode().value()).isEqualTo(201);

        verify(workshopCreationRequestRepository, never()).save(any());
        verifyNoInteractions(emailService);
    }

    @Test
    void theSameAddressWithinADayGetsNoSecondEmail() {
        when(workshopCreationRequestRepository.existsByEmailIgnoreCaseAndCreatedAtAfter(
                eq("jeanne@example.com"), any(LocalDateTime.class))).thenReturn(true);

        assertThat(publicController.createWorkshopRequest(form).getStatusCode().value()).isEqualTo(201);

        verify(workshopCreationRequestRepository, never()).save(any());
        verifyNoInteractions(emailService);
    }
}
