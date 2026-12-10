package com.monpetitatelier.service.admin;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.*;
import com.monpetitatelier.service.AdminInboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AccountFollowUpServiceTest {

    private final GarageRepository garages = mock(GarageRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AdminEmailTemplateRepository templates = mock(AdminEmailTemplateRepository.class);
    private final AdminInboxService inbox = mock(AdminInboxService.class);
    private final AppProperties app = new AppProperties();
    private AccountFollowUpService service;

    private final UUID garageId = UUID.randomUUID();
    private Garage garage;

    @BeforeEach
    void setUp() {
        app.setUrl("https://www.monpetitatelier.app");
        service = new AccountFollowUpService(garages, users, mock(AdminGarageNoteRepository.class),
                mock(AdminTagRepository.class), mock(AdminGarageReminderRepository.class), templates, inbox, app);
        garage = Garage.builder().name("Garage du Port").city("Lorient").email("contact@garageduport.fr").build();
        garage.setId(garageId);
        when(garages.findById(garageId)).thenReturn(Optional.of(garage));
        when(templates.findByTemplateKey("welcome")).thenReturn(Optional.of(AdminEmailTemplate.builder()
                .templateKey("welcome").name("Bienvenue")
                .subject("Bienvenue, {atelier}").body("Bonjour {prenom},\n\nConnexion : {lien}").build()));
        when(inbox.start(any(), any())).thenReturn(AdminConversation.builder().contactEmail("x").build());
    }

    private void owner(String firstName, String email) {
        User u = User.builder().firstName(firstName).lastName("Le Goff").email(email).role(UserRole.GARAGE_OWNER).build();
        when(users.findByGarageIdAndRole(garageId, UserRole.GARAGE_OWNER)).thenReturn(List.of(u));
    }

    @Test
    @DisplayName("Le modèle est rempli avec le prénom du gérant, l'atelier et le lien")
    void preview() {
        owner("Yann", "yann@garageduport.fr");
        AccountFollowUpService.Draft d = service.preview(garageId, "welcome");

        assertThat(d.to()).isEqualTo("yann@garageduport.fr");
        assertThat(d.subject()).isEqualTo("Bienvenue, Garage du Port");
        assertThat(d.body()).isEqualTo("Bonjour Yann,\n\nConnexion : https://www.monpetitatelier.app/login");
    }

    @Test
    @DisplayName("Sans prénom connu : « Bonjour, » et non « Bonjour , »")
    void missingFirstName() {
        assertThat(AccountFollowUpService.fill("Bonjour {prenom},", Map.of("prenom", ""))).isEqualTo("Bonjour,");
    }

    @Test
    @DisplayName("L'envoi passe par la messagerie avec l'atelier, jamais une adresse prise du formulaire")
    void sendUsesGarageNotForm() {
        owner("Yann", "yann@garageduport.fr");
        service.sendTemplate(garageId, "welcome", "Objet retouché", null, null);

        ArgumentCaptor<AdminInboxService.NewConversation> captor = ArgumentCaptor.forClass(AdminInboxService.NewConversation.class);
        verify(inbox).start(captor.capture(), eq(null));
        assertThat(captor.getValue().garageId()).isEqualTo(garageId);
        assertThat(captor.getValue().email()).isNull();
        assertThat(captor.getValue().subject()).isEqualTo("Objet retouché");
        assertThat(captor.getValue().body()).startsWith("Bonjour Yann,");
    }

    @Test
    @DisplayName("Un atelier sans gérant ni adresse : refus clair, rien n'est envoyé")
    void noAddress() {
        garage.setEmail(null);
        when(users.findByGarageIdAndRole(garageId, UserRole.GARAGE_OWNER)).thenReturn(List.of());

        assertThatThrownBy(() -> service.sendTemplate(garageId, "welcome", null, null, null))
                .isInstanceOf(BadRequestException.class);
        verify(inbox, never()).start(any(), any());
    }
}
