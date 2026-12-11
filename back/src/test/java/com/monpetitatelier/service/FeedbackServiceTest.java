package com.monpetitatelier.service;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.AdminConversation;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.UserFeedback;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.UserFeedbackRepository;
import com.monpetitatelier.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class FeedbackServiceTest {

    private final UserFeedbackRepository repo = mock(UserFeedbackRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final EmailService email = mock(EmailService.class);
    private final AdminInboxService inbox = mock(AdminInboxService.class);
    private FeedbackService service;
    private User user;

    @BeforeEach
    void setUp() {
        AppProperties app = new AppProperties();
        app.setUrl("https://www.monpetitatelier.app");
        service = new FeedbackService(repo, users, mock(GarageRepository.class), email, inbox, app);
        ReflectionTestUtils.setField(service, "adminNotificationEmail", "equipe@monpetitatelier.app");
        Garage garage = Garage.builder().name("Garage <b>du</b> Port").build();
        garage.setId(UUID.randomUUID());
        user = User.builder().firstName("Yann").lastName("Le Goff").email("yann@example.fr").garage(garage).build();
        user.setId(UUID.randomUUID());
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    @DisplayName("Un retour est gardé avec la page en modèle, et l'équipe prévenue (texte échappé)")
    void submitKeepsRouteTemplate() {
        UUID quoteId = UUID.randomUUID();
        UserFeedback f = service.submit(user, "bug", "PDF vide", "<script>x</script>",
                "/garages/" + UUID.randomUUID() + "/quotes/" + quoteId + "?tab=lignes");

        assertThat(f.getRoute()).isEqualTo("/garages/{id}/quotes/{id}");
        assertThat(f.getStatus()).isEqualTo(UserFeedback.NEW);
        assertThat(f.getGarageId()).isEqualTo(user.getGarage().getId());
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(email).sendEmail(eq("equipe@monpetitatelier.app"), eq("[Retour][Bug] PDF vide"), html.capture());
        assertThat(html.getValue()).doesNotContain("<script>").doesNotContain("<b>du</b>");
    }

    @Test
    @DisplayName("Un sujet ou un message vide est refusé")
    void emptyRefused() {
        assertThatThrownBy(() -> service.submit(user, "bug", " ", "x", null)).isInstanceOf(BadRequestException.class);
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("La réponse part par la messagerie, au compte qui a écrit, et le retour passe « en cours »")
    void replyGoesToAccount() {
        UserFeedback f = UserFeedback.builder().type("question").subject("Export comptable").message("?")
                .userId(user.getId()).build();
        f.setId(UUID.randomUUID());
        when(repo.findById(f.getId())).thenReturn(Optional.of(f));
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        AdminConversation conv = AdminConversation.builder().build();
        conv.setId(UUID.randomUUID());
        when(inbox.start(any(), any())).thenReturn(conv);

        service.reply(f.getId(), "Bonjour, c'est dans Paramètres.", null);

        ArgumentCaptor<AdminInboxService.NewConversation> c = ArgumentCaptor.forClass(AdminInboxService.NewConversation.class);
        verify(inbox).start(c.capture(), any());
        assertThat(c.getValue().userId()).isEqualTo(user.getId());
        assertThat(c.getValue().email()).isNull();
        assertThat(c.getValue().subject()).isEqualTo("Re: Export comptable");
        assertThat(f.getStatus()).isEqualTo(UserFeedback.IN_PROGRESS);
        assertThat(f.getConversationId()).isEqualTo(conv.getId());
        verify(email, never()).sendEmail(anyString(), anyString(), anyString());
    }
}
