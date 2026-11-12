package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.enums.ServiceCategory;
import com.monpetitatelier.event.GarageAddressChangedEvent;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.GarageServiceRepository;
import com.monpetitatelier.util.AuditAction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Accord pour l'annuaire, adresse modifiée et catégorie de prestation, côté fiche atelier. */
class GarageDirectoryListingTest {

    private final GarageRepository garageRepository = mock(GarageRepository.class);
    private final GarageServiceRepository serviceRepository = mock(GarageServiceRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final AuditLogService audit = mock(AuditLogService.class);
    private final GarageManagementService service =
            new GarageManagementService(garageRepository, serviceRepository, events, audit);

    private final UUID id = UUID.randomUUID();
    private Garage garage;

    @BeforeEach
    void setUp() {
        garage = Garage.builder().name("Garage Martin").slug("martin")
                .addressLine1("12 rue du Port").zipCode("56000").city("Vannes")
                .latitude(47.65).longitude(-2.76).geocodedAt(LocalDateTime.now()).build();
        garage.setId(id);
        when(garageRepository.findById(id)).thenReturn(Optional.of(garage));
        when(garageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Un atelier n'est pas dans l'annuaire tant que le gérant ne l'a pas accepté")
    void notListedByDefault() {
        assertThat(Garage.builder().name("x").slug("x").build().isDirectoryListed()).isFalse();
    }

    @Test
    @DisplayName("Accepter l'annuaire : daté et journalisé ; le retirer efface la date")
    void listAndUnlist() {
        service.setDirectoryListed(id, true);
        assertThat(garage.isDirectoryListed()).isTrue();
        assertThat(garage.getDirectoryListedAt()).isNotNull();
        verify(audit).logCurrentUser(eq(id), eq(AuditAction.GARAGE_DIRECTORY_LISTED), any(), any(), any());

        service.setDirectoryListed(id, false);
        assertThat(garage.isDirectoryListed()).isFalse();
        assertThat(garage.getDirectoryListedAt()).isNull();
        verify(audit).logCurrentUser(eq(id), eq(AuditAction.GARAGE_DIRECTORY_UNLISTED), any(), any(), any());
    }

    @Test
    @DisplayName("Même valeur renvoyée : rien n'est journalisé")
    void unchangedIsSilent() {
        service.setDirectoryListed(id, false);
        verifyNoInteractions(audit);
    }

    @Test
    @DisplayName("Adresse modifiée : ancienne position effacée et nouvelle localisation demandée")
    void addressChange() {
        service.updateGarage(id, Garage.builder().addressLine1("3 place des Lices").build());

        assertThat(garage.getLatitude()).isNull();
        assertThat(garage.getGeocodedAt()).isNull();
        verify(events).publishEvent(new GarageAddressChangedEvent(id));
    }

    @Test
    @DisplayName("Autre champ modifié : la position est gardée, aucune localisation")
    void otherFieldChange() {
        service.updateGarage(id, Garage.builder().phone("02 97 00 00 00").addressLine1("12 rue du Port").build());

        assertThat(garage.getLatitude()).isEqualTo(47.65);
        verify(events, never()).publishEvent(any());
    }

    @Test
    @DisplayName("Catégorie de prestation : posée, puis retirée")
    void serviceCategory() {
        UUID serviceId = UUID.randomUUID();
        GarageService existing = GarageService.builder().name("Vidange").durationMinutes(60).garage(garage).build();
        when(serviceRepository.findByIdAndGarageId(serviceId, id)).thenReturn(Optional.of(existing));
        when(serviceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.updateService(id, serviceId, GarageService.builder().category(ServiceCategory.SERVICING).build());
        assertThat(existing.getCategory()).isEqualTo(ServiceCategory.SERVICING);

        service.updateService(id, serviceId, GarageService.builder().build());
        assertThat(existing.getCategory()).isNull();
    }
}
