package com.monpetitatelier.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.monpetitatelier.dto.request.PublicPageRequest;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.enums.FacadeBuilding;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.GarageServiceRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** « Ma page » : la façade, la photo et les textes de la page publique, réglés par le gérant. */
class PublicPageTest {

    private static final String FACADE = """
            {"building":"SHED","sign":"NEON","bays":3,"accent":"#C8401C","wall":"#EFE3CF","door":"#3E6E73","signText":" Chez Paul "}""";

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private final GarageRepository garageRepository = mock(GarageRepository.class);
    private final GarageManagementService service = new GarageManagementService(
            garageRepository, mock(GarageServiceRepository.class),
            mock(ApplicationEventPublisher.class), mock(AuditLogService.class));

    private final UUID id = UUID.randomUUID();
    private Garage garage;

    @BeforeEach
    void setUp() {
        garage = Garage.builder().name("Garage des Tilleuls").slug("garage-des-tilleuls").siret("90817263500011")
                .logoUrl("/uploads/logo.png").coverPhotoUrl("/uploads/photo.jpg").build();
        garage.setId(id);
        when(garageRepository.findById(id)).thenReturn(Optional.of(garage));
        when(garageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Enregistre la façade, efface ce qui a été vidé, ne touche pas au reste de la fiche")
    void savesFacadeAndClearsEmptyFields() throws Exception {
        PublicPageRequest request = read("{\"facade\":" + FACADE + ",\"description\":\" Depuis 1987. \",\"coverPhotoUrl\":\"\"}");

        assertThat(validator.validate(request)).isEmpty();
        service.updatePublicPage(id, request);

        assertThat(garage.getFacade().getBuilding()).isEqualTo(FacadeBuilding.SHED);
        assertThat(garage.getFacade().getSignText()).isEqualTo("Chez Paul");
        assertThat(garage.getDescription()).isEqualTo("Depuis 1987.");
        assertThat(garage.getCoverPhotoUrl()).isNull();
        assertThat(garage.getLogoUrl()).isNull();
        assertThat(garage.getSiret()).isEqualTo("90817263500011");
    }

    /** Les couleurs entrent telles quelles dans le dessin de la page publique. */
    @ParameterizedTest
    @ValueSource(strings = {"red", "#FFF", "#C8401C\\\"/><script>", "url(#x)"})
    @DisplayName("Une couleur qui n'est pas #RRGGBB est refusée")
    void rejectsAnythingButAHexColor(String color) throws Exception {
        assertThat(validator.validate(read("{\"facade\":" + FACADE.replace("#C8401C", color) + "}"))).isNotEmpty();
    }

    private static PublicPageRequest read(String json) throws Exception {
        return new ObjectMapper().readValue(json, PublicPageRequest.class);
    }
}
