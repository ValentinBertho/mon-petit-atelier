package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.AuthResponse;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Invariants de sécurité des sessions « voir en tant que ».
 *
 * <p>La fonctionnalité donne à un administrateur l'identité d'un utilisateur : ce sont ces gardes
 * qui la séparent d'une porte dérobée. Chacun d'eux vaut d'être verrouillé par un test, parce
 * qu'aucun ne se voit à l'usage normal — ils ne se manifestent que le jour où quelque chose tourne
 * mal.
 */
@ExtendWith(MockitoExtension.class)
class ImpersonationServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private ClientRepository clientRepository;
    @Mock private GarageModuleService garageModuleService;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private ImpersonationService impersonationService;

    private User admin;
    private User owner;

    @BeforeEach
    void setUp() {
        admin = User.builder().email("admin@mpa.fr").firstName("Admin").lastName("Plateforme")
                .role(UserRole.ADMIN).enabled(true).build();
        admin.setId(UUID.randomUUID());

        Garage garage = Garage.builder().name("Garage Martin").slug("garage-martin").build();
        garage.setId(UUID.randomUUID());

        owner = User.builder().email("pierre@garage.fr").firstName("Pierre").lastName("Martin")
                .role(UserRole.GARAGE_OWNER).enabled(true).garage(garage).build();
        owner.setId(UUID.randomUUID());
    }

    @Test
    @DisplayName("Usurper un autre ADMIN est refusé")
    void cannotImpersonateAnotherAdmin() {
        User otherAdmin = User.builder().email("admin2@mpa.fr").role(UserRole.ADMIN).enabled(true).build();
        otherAdmin.setId(UUID.randomUUID());
        when(userRepository.findById(otherAdmin.getId())).thenReturn(Optional.of(otherAdmin));

        assertThatThrownBy(() -> impersonationService.impersonate(otherAdmin.getId(), admin))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("administrateur");

        verify(jwtTokenProvider, never()).generateImpersonationToken(any(), anyString());
    }

    @Test
    @DisplayName("Usurper un compte désactivé est refusé")
    void cannotImpersonateDisabledAccount() {
        owner.setEnabled(false);
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> impersonationService.impersonate(owner.getId(), admin))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("désactivé");

        verify(jwtTokenProvider, never()).generateImpersonationToken(any(), anyString());
    }

    @Test
    @DisplayName("Le jeton émis porte l'admin réel et la session est journalisée")
    void impersonationMintsTokenCarryingTheActorAndIsAudited() {
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(jwtTokenProvider.generateImpersonationToken(any(), eq("admin@mpa.fr"))).thenReturn("jeton-usurpation");
        when(jwtTokenProvider.getImpersonationExpirationMs()).thenReturn(1_800_000L);
        when(garageModuleService.getEnabledModules(any())).thenReturn(java.util.List.of());

        AuthResponse response = impersonationService.impersonate(owner.getId(), admin);

        assertThat(response.getToken()).isEqualTo("jeton-usurpation");
        assertThat(response.getEmail()).isEqualTo("pierre@garage.fr");
        assertThat(response.getImpersonatedBy()).isEqualTo("admin@mpa.fr");
        // Aucun refresh token : une session d'observation ne doit pas pouvoir être prolongée.
        assertThat(response.getRefreshToken()).isNull();
        verify(auditLogService).log(eq(admin.getId()), eq("admin@mpa.fr"),
                eq("ADMIN:IMPERSONATE_START"), eq("User"), eq(owner.getId().toString()), anyString());
    }

    @Test
    @DisplayName("Sortie de session : un acteur rétrogradé ne récupère pas de jeton admin")
    void stopImpersonationRejectsActorWhoLostAdminRole() {
        admin.setRole(UserRole.GARAGE_OWNER); // rétrogradé pendant la session
        when(userRepository.findByEmail("admin@mpa.fr")).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> impersonationService.stopImpersonation("admin@mpa.fr", "pierre@garage.fr"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("droits d'administration");

        verify(jwtTokenProvider, never()).generateToken(any());
    }

    @Test
    @DisplayName("Sortie de session : un acteur désactivé ne récupère pas de jeton admin")
    void stopImpersonationRejectsDisabledActor() {
        admin.setEnabled(false);
        when(userRepository.findByEmail("admin@mpa.fr")).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> impersonationService.stopImpersonation("admin@mpa.fr", "pierre@garage.fr"))
                .isInstanceOf(BadRequestException.class);

        verify(jwtTokenProvider, never()).generateToken(any());
    }

    @Test
    @DisplayName("Sortie de session : l'admin retrouve une session complète et l'audit est écrit")
    void stopImpersonationRestoresAdminSession() {
        when(userRepository.findByEmail("admin@mpa.fr")).thenReturn(Optional.of(admin));
        when(jwtTokenProvider.generateToken(any())).thenReturn("jeton-admin");
        when(jwtTokenProvider.generateRefreshToken(any())).thenReturn("refresh-admin");

        AuthResponse response = impersonationService.stopImpersonation("admin@mpa.fr", "pierre@garage.fr");

        assertThat(response.getToken()).isEqualTo("jeton-admin");
        assertThat(response.getRefreshToken()).isEqualTo("refresh-admin");
        assertThat(response.getRole()).isEqualTo("ADMIN");
        assertThat(response.getImpersonatedBy()).isNull();
        verify(auditLogService).log(eq(admin.getId()), eq("admin@mpa.fr"),
                eq("ADMIN:IMPERSONATE_STOP"), eq("User"), isNull(), anyString());
    }
}
