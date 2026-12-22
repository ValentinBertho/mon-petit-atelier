package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.GarageServiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Un atelier créé depuis une demande d'inscription démarre en garage auto ; le gérant choisit ensuite son type. */
class GarageTypeChangeTest {

    private final GarageRepository garageRepository = mock(GarageRepository.class);
    private final GarageManagementService service = new GarageManagementService(
            garageRepository, mock(GarageServiceRepository.class),
            mock(ApplicationEventPublisher.class), mock(AuditLogService.class));

    private final UUID id = UUID.randomUUID();
    private Garage garage;

    @BeforeEach
    void setUp() {
        garage = Garage.builder().name("Cycles Durand").slug("cycles-durand").build();
        garage.setId(id);
        when(garageRepository.findById(id)).thenReturn(Optional.of(garage));
        when(garageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Le gérant passe son atelier en atelier vélo")
    void becomesBikeWorkshop() {
        service.setGarageType(id, "cycle");
        assertThat(garage.getGarageType()).isEqualTo(GarageType.CYCLE);
        verify(garageRepository).save(garage);
    }

    @Test
    @DisplayName("Type inconnu : 400, l'atelier ne change pas")
    void unknownType() {
        assertThatThrownBy(() -> service.setGarageType(id, "BATEAU")).isInstanceOf(BadRequestException.class);
        assertThat(garage.getGarageType()).isEqualTo(GarageType.AUTO);
        verify(garageRepository, never()).save(any());
    }

    @Test
    @DisplayName("Mise à jour de la fiche sans type : le type déjà choisi est gardé")
    void otherUpdatesKeepType() {
        garage.setGarageType(GarageType.CYCLE);
        service.updateGarage(id, Garage.builder().name("Cycles Durand & fils").build());
        assertThat(garage.getGarageType()).isEqualTo(GarageType.CYCLE);
    }

    @Test
    @DisplayName("SIRET laissé vide : enregistré comme absent, sinon le deuxième atelier dans ce cas est refusé")
    void blankSiretIsStoredAsAbsent() {
        service.updateGarage(id, Garage.builder().siret(" ").build());
        assertThat(garage.getSiret()).isNull();
        service.updateGarage(id, Garage.builder().siret(" 12345678900012 ").build());
        assertThat(garage.getSiret()).isEqualTo("12345678900012");
    }
}
