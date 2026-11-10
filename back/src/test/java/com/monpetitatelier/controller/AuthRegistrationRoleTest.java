package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.RegisterRequest;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.security.JwtTokenProvider;
import com.monpetitatelier.service.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Inscription publique : le rôle ne doit jamais venir du corps de la requête.
 *
 * <p>{@code POST /auth/register} est une route non authentifiée. Honorer un rôle fourni par
 * l'appelant permettait à n'importe qui d'obtenir un compte ADMIN plateforme, donc l'accès à
 * {@code /admin/**} : suppression forcée de garages, remise à zéro de la base, lecture des données
 * de tous les ateliers.
 */
@ExtendWith(MockitoExtension.class)
class AuthRegistrationRoleTest {

    @Mock private AuthService authService;
    @Mock private ClientRepository clientRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private TokenBlacklistService tokenBlacklistService;
    @Mock private SseTokenService sseTokenService;
    @Mock private UserDetailsService userDetailsService;
    @Mock private GarageModuleService garageModuleService;

    @InjectMocks private AuthController authController;

    private RegisterRequest requestWithRole(String role) throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("attaquant@example.com");
        request.setPassword("motdepasse123");
        request.setFirstName("Jean");
        request.setLastName("Test");

        // Le champ `role` a été retiré du DTO ; on tente quand même de l'y remettre par réflexion
        // pour prouver qu'aucun chemin ne le lit.
        for (Field field : RegisterRequest.class.getDeclaredFields()) {
            if (field.getName().equals("role")) {
                field.setAccessible(true);
                field.set(request, role);
            }
        }
        return request;
    }

    private void stubRegistration(UserRole persistedRole) {
        User created = User.builder()
                .email("attaquant@example.com")
                .firstName("Jean")
                .lastName("Test")
                .role(persistedRole)
                .build();
        created.setId(UUID.randomUUID());

        lenient().when(authService.register(anyString(), anyString(), anyString(), anyString(), any(), any()))
                .thenReturn(created);
        lenient().when(authService.login(anyString(), anyString()))
                .thenReturn(Map.of("token", "jwt", "refreshToken", "refresh"));
        lenient().when(clientRepository.findByUserIdOrderByCreatedAtAsc(any())).thenReturn(java.util.List.of());
    }

    @Test
    @DisplayName("Le DTO d'inscription n'expose plus de champ role")
    void registerRequestHasNoRoleField() {
        assertThat(RegisterRequest.class.getDeclaredFields())
                .noneMatch(f -> f.getName().equals("role"));
    }

    @Test
    @DisplayName("L'inscription publique force le rôle CLIENT")
    void registrationAlwaysUsesClientRole() throws Exception {
        stubRegistration(UserRole.CLIENT);

        authController.register(requestWithRole("ADMIN"));

        ArgumentCaptor<UserRole> roleCaptor = ArgumentCaptor.forClass(UserRole.class);
        verify(authService).register(anyString(), anyString(), anyString(), anyString(), any(),
                roleCaptor.capture());
        assertThat(roleCaptor.getValue()).isEqualTo(UserRole.CLIENT);
    }

    @Test
    @DisplayName("Aucune tentative d'élévation ne produit un rôle privilégié")
    void noEscalationIsPossible() throws Exception {
        for (String attempt : new String[]{"ADMIN", "admin", "GARAGE_OWNER", "MECHANIC"}) {
            stubRegistration(UserRole.CLIENT);
            authController.register(requestWithRole(attempt));
        }

        ArgumentCaptor<UserRole> roleCaptor = ArgumentCaptor.forClass(UserRole.class);
        verify(authService, org.mockito.Mockito.times(4))
                .register(anyString(), anyString(), anyString(), anyString(), any(), roleCaptor.capture());
        assertThat(roleCaptor.getAllValues()).containsOnly(UserRole.CLIENT);
    }
}
