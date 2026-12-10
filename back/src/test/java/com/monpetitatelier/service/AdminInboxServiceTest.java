package com.monpetitatelier.service;

import com.monpetitatelier.config.AdminInboxProperties;
import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.config.MailProperties;
import com.monpetitatelier.entity.AdminConversation;
import com.monpetitatelier.entity.AdminMessage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.WorkshopCreationRequest;
import com.monpetitatelier.entity.enums.AdminContactType;
import com.monpetitatelier.entity.enums.AdminMessageStatus;
import com.monpetitatelier.exception.EmailSendException;
import com.monpetitatelier.repository.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AdminInboxServiceTest {

    @Mock private AdminConversationRepository conversationRepository;
    @Mock private AdminMessageRepository messageRepository;
    @Mock private WorkshopCreationRequestRepository workshopRequestRepository;
    @Mock private GarageRepository garageRepository;
    @Mock private UserRepository userRepository;
    @Mock private EntityManager entityManager;
    @Mock private EmailService emailService;

    private AdminInboxService service;

    @BeforeEach
    void setUp() {
        AdminInboxProperties inbox = new AdminInboxProperties();
        inbox.setFrom("contact@monpetitatelier.app");
        inbox.setReplyDomain("reponses.monpetitatelier.app");
        inbox.setWebhookSecret("whsec_x");
        MailProperties mail = new MailProperties();
        mail.setFrom("noreply@monpetitatelier.app");
        AppProperties app = new AppProperties();
        app.setUrl("https://www.monpetitatelier.app");
        service = new AdminInboxService(conversationRepository, messageRepository, workshopRequestRepository,
                garageRepository, userRepository, entityManager, emailService, inbox, mail, app);
        ReflectionTestUtils.setField(service, "adminNotificationEmail", "anne@example.com");
        when(conversationRepository.save(any())).thenAnswer(i -> {
            AdminConversation c = i.getArgument(0);
            if (c.getId() == null) c.setId(UUID.randomUUID());
            return c;
        });
        when(messageRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(emailService.renderLayout(any(), any(), any())).thenReturn("<html/>");
    }

    @Test
    void aMessageToAWorkshopRequestGoesToTheRequestAddressWithItsOwnReplyAddress() {
        WorkshopCreationRequest wr = WorkshopCreationRequest.builder().workshopName("PARINI MOTORS")
                .contactFirstName("Luca").contactLastName("Parini").email("luca@parini.example").build();
        wr.setId(UUID.randomUUID());
        when(workshopRequestRepository.findById(wr.getId())).thenReturn(Optional.of(wr));
        when(emailService.sendDirect(any(), any(), any(), any(), any(), any(), any())).thenReturn("re_1");

        AdminConversation c = service.start(AdminInboxService.NewConversation.builder()
                .workshopRequestId(wr.getId()).email("ignore@pirate.example")
                .subject("Votre demande").body("Bonjour Luca").build(), author());

        assertThat(c.getContactType()).isEqualTo(AdminContactType.WORKSHOP_REQUEST);
        assertThat(c.getContactEmail()).isEqualTo("luca@parini.example");
        verify(emailService).sendDirect(eq("contact@monpetitatelier.app"), eq("Mon Petit Atelier"),
                eq("r-" + c.getReplyToken() + "@reponses.monpetitatelier.app"), eq("luca@parini.example"),
                eq("Votre demande"), any(), isNull());
    }

    @Test
    void aFailedSendIsKeptAndMarkedFailed() {
        AdminConversation c = conversation("x@example.com");
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(emailService.sendDirect(any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new EmailSendException(422, "refusé"));

        AdminMessage m = service.reply(c.getId(), "Re-bonjour", author());

        assertThat(m.getStatus()).isEqualTo(AdminMessageStatus.FAILED);
        assertThat(m.getSubject()).isEqualTo("Re: Sujet");
    }

    @Test
    void aReplyIsFiledInTheConversationNamedByItsReplyAddress() {
        AdminConversation c = conversation("luca@parini.example");
        when(conversationRepository.findByReplyToken(c.getReplyToken())).thenReturn(Optional.of(c));

        Optional<AdminConversation> filed = service.receive(AdminInboxService.InboundEmail.builder()
                .providerId("in_1").from("Luca <Luca@Parini.example>")
                .recipients(List.of("r-" + c.getReplyToken() + "@reponses.monpetitatelier.app"))
                .subject("Re: Sujet")
                .text("Merci, ça me va.\n\nLe mer. 10 déc. 2026 à 14:30, Mon Petit Atelier <contact@monpetitatelier.app> a écrit :\n> Bonjour")
                .build());

        assertThat(filed).contains(c);
        assertThat(c.getUnreadCount()).isEqualTo(1);
        ArgumentCaptor<AdminMessage> saved = ArgumentCaptor.forClass(AdminMessage.class);
        verify(messageRepository).save(saved.capture());
        assertThat(saved.getValue().getBody()).isEqualTo("Merci, ça me va.");
        verify(emailService).sendEmail(eq("anne@example.com"), contains("Luca"), any());
    }

    @Test
    void anUnknownSenderOpensANewConversation_andOwnOrDuplicateEmailsAreIgnored() {
        when(conversationRepository.findByContactEmailIgnoreCaseOrderByLastMessageAtDesc(any())).thenReturn(List.of());
        when(workshopRequestRepository.findAll()).thenReturn(List.of());
        when(userRepository.findByEmailIgnoreCase(any())).thenReturn(Optional.empty());

        Optional<AdminConversation> created = service.receive(AdminInboxService.InboundEmail.builder()
                .providerId("in_2").from("nouveau@example.com").recipients(List.of("contact@monpetitatelier.app"))
                .subject("Re: Question").html("<p>Bonjour,<br>une question</p><blockquote>vieux</blockquote>").build());
        assertThat(created).isPresent();
        assertThat(created.get().getSubject()).isEqualTo("Question");
        assertThat(created.get().getContactType()).isEqualTo(AdminContactType.OTHER);

        assertThat(service.receive(AdminInboxService.InboundEmail.builder().providerId("in_3")
                .from("r-abc@reponses.monpetitatelier.app").text("boucle").build())).isEmpty();
        when(messageRepository.existsByProviderMessageId("in_2")).thenReturn(true);
        assertThat(service.receive(AdminInboxService.InboundEmail.builder().providerId("in_2")
                .from("nouveau@example.com").text("x").build())).isEmpty();
    }

    @Test
    void quotedTextIsRemovedFromRepliesButNotFromPlainMessages() {
        assertThat(AdminInboxService.cleanBody("Oui\n\nOn Wed, Dec 10, 2026 at 2:30 PM X <x@y.z>\nwrote:\n> hello"))
                .isEqualTo("Oui");
        assertThat(AdminInboxService.cleanBody("Ligne 1\n> citation")).isEqualTo("Ligne 1");
        assertThat(AdminInboxService.cleanBody("Juste un message")).isEqualTo("Juste un message");
        assertThat(AdminInboxService.htmlToText("<div>A &amp; B</div><div>C</div>")).isEqualTo("A & B\nC");
    }

    private AdminConversation conversation(String email) {
        AdminConversation c = AdminConversation.builder().subject("Sujet").contactEmail(email)
                .contactType(AdminContactType.OTHER).replyToken("tok123").build();
        c.setId(UUID.randomUUID());
        c.setCreatedAt(LocalDateTime.now());
        return c;
    }

    private User author() {
        User u = new User();
        u.setFirstName("Anne");
        return u;
    }
}
