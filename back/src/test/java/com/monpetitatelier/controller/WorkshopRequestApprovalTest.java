package com.monpetitatelier.controller;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.VerificationToken;
import com.monpetitatelier.entity.WorkshopCreationRequest;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.entity.enums.TokenType;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.entity.enums.WorkshopRequestStatus;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.repository.WorkshopCreationRequestRepository;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.GarageModuleService;
import com.monpetitatelier.service.VerificationTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Validation d'une demande d'ouverture d'atelier : le gérant reçoit son e-mail de bienvenue, et un
 * compte déjà existant n'est jamais déplacé dans l'atelier demandé.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WorkshopRequestApprovalTest {

    @Mock private WorkshopCreationRequestRepository workshopCreationRequestRepository;
    @Mock private UserRepository userRepository;
    @Mock private GarageRepository garageRepository;
    @Mock private GarageModuleService garageModuleService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private VerificationTokenService verificationTokenService;
    @Mock private EmailService emailService;

    @InjectMocks private AdminController adminController;

    private final UUID requestId = UUID.randomUUID();
    private WorkshopCreationRequest request;

    @BeforeEach
    void setUp() {
        request = WorkshopCreationRequest.builder()
                .workshopName("Cycles du Port")
                .contactFirstName("Jeanne")
                .contactLastName("Roue")
                .email("jeanne@example.com")
                .city("Lorient")
                .garageType(GarageType.CYCLE)
                .status(WorkshopRequestStatus.PENDING)
                .build();
        request.setId(requestId);
        when(workshopCreationRequestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(workshopCreationRequestRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(garageRepository.findAll()).thenReturn(List.of());
        when(garageRepository.findBySlug(anyString())).thenReturn(Optional.empty());
        when(garageRepository.save(any())).thenAnswer(i -> {
            Garage g = i.getArgument(0);
            g.setId(UUID.randomUUID());
            return g;
        });
        when(userRepository.save(any())).thenAnswer(i -> {
            User u = i.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
    }

    @Test
    void approvalSendsTheWelcomeEmailToTheNewOwner() {
        when(userRepository.existsByEmailIgnoreCase("jeanne@example.com")).thenReturn(false);
        VerificationToken token = VerificationToken.builder().token("jeton-123").build();
        when(verificationTokenService.createToken(any(User.class), eq(TokenType.FIRST_CONNECTION), eq(24)))
                .thenReturn(token);

        Map<String, Object> body = adminController
                .updateWorkshopRequestStatus(requestId, Map.of("status", "APPROVED")).getBody();

        ArgumentCaptor<User> owner = ArgumentCaptor.forClass(User.class);
        verify(verificationTokenService).createToken(owner.capture(), eq(TokenType.FIRST_CONNECTION), eq(24));
        assertThat(owner.getValue().getEmail()).isEqualTo("jeanne@example.com");
        assertThat(owner.getValue().getRole()).isEqualTo(UserRole.GARAGE_OWNER);
        assertThat(owner.getValue().getGarage().getGarageType()).isEqualTo(GarageType.CYCLE);
        verify(emailService).sendFirstConnectionEmail("jeanne@example.com", "Jeanne", "jeton-123");
        assertThat(body).containsEntry("firstConnectionEmailSent", true);
    }

    @Test
    void approvalStillOpensTheWorkshopWhenTheEmailFails() {
        when(userRepository.existsByEmailIgnoreCase(anyString())).thenReturn(false);
        when(verificationTokenService.createToken(any(User.class), any(), anyInt()))
                .thenReturn(VerificationToken.builder().token("jeton").build());
        doThrow(new RuntimeException("Resend indisponible"))
                .when(emailService).sendFirstConnectionEmail(anyString(), anyString(), anyString());

        Map<String, Object> body = adminController
                .updateWorkshopRequestStatus(requestId, Map.of("status", "APPROVED")).getBody();

        assertThat(body).containsEntry("firstConnectionEmailSent", false);
        assertThat(body.get("createdGarageId")).isNotNull();
    }

    @Test
    void approvalIsRefusedWhenTheAddressAlreadyHasAnAccount() {
        request.setEmail("Francois.Dupont@monpetitatelier.fr");
        when(userRepository.existsByEmailIgnoreCase("Francois.Dupont@monpetitatelier.fr")).thenReturn(true);

        assertThatThrownBy(() -> adminController
                .updateWorkshopRequestStatus(requestId, Map.of("status", "APPROVED")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Un compte existe déjà");

        verify(garageRepository, never()).save(any());
        verify(userRepository, never()).save(any());
        verify(emailService, never()).sendFirstConnectionEmail(anyString(), anyString(), anyString());
    }
}
