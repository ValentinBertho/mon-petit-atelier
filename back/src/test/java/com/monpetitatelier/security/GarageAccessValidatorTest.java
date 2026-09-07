package com.monpetitatelier.security;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Cloisonnement multi-atelier : la décision d'accès elle-même.
 *
 * <p>{@code @PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")} garde
 * l'ensemble des routes scopées par garage ; c'est donc cette méthode qui décide si un utilisateur
 * du garage A peut lire ou écrire une ressource du garage B. Le test compagnon
 * {@link GarageScopedEndpointGuardTest} vérifie qu'aucune route scopée n'échappe à ce garde-fou.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GarageAccessValidatorTest {

    private static final UUID GARAGE_A = UUID.randomUUID();
    private static final UUID GARAGE_B = UUID.randomUUID();

    @Mock private UserRepository userRepository;

    private GarageAccessValidator validator;

    @BeforeEach
    void setUp() {
        validator = new GarageAccessValidator(userRepository);
    }

    @ParameterizedTest(name = "Un {0} du garage A n''atteint pas le garage B")
    @EnumSource(value = UserRole.class, names = {"GARAGE_OWNER", "MECHANIC"})
    @DisplayName("Un membre du garage A n'atteint aucune ressource du garage B")
    void staffOfOneGarageCannotReachAnother(UserRole role) {
        givenUser("pierre@garage-a.fr", role, GARAGE_A);

        assertThat(validator.hasAccess(authentication("pierre@garage-a.fr"), GARAGE_A)).isTrue();
        assertThat(validator.hasAccess(authentication("pierre@garage-a.fr"), GARAGE_B)).isFalse();
    }

    @Test
    @DisplayName("Un client, rattaché à aucun garage, n'atteint rien")
    void clientHasNoGarageScope() {
        givenUser("marie@example.fr", UserRole.CLIENT, null);

        assertThat(validator.hasAccess(authentication("marie@example.fr"), GARAGE_A)).isFalse();
        assertThat(validator.hasAccess(authentication("marie@example.fr"), GARAGE_B)).isFalse();
    }

    @Test
    @DisplayName("Un admin plateforme atteint tous les ateliers")
    void adminReachesEveryGarage() {
        givenUser("admin@mpa.fr", UserRole.ADMIN, null);

        assertThat(validator.hasAccess(authentication("admin@mpa.fr"), GARAGE_A)).isTrue();
        assertThat(validator.hasAccess(authentication("admin@mpa.fr"), GARAGE_B)).isTrue();
    }

    @Test
    @DisplayName("Un compte inconnu du référentiel est refusé")
    void unknownAccountIsRejected() {
        when(userRepository.findByEmail("fantome@example.fr")).thenReturn(Optional.empty());

        assertThat(validator.hasAccess(authentication("fantome@example.fr"), GARAGE_A)).isFalse();
    }

    @Test
    @DisplayName("Absence d'authentification ou de garage cible : refus")
    void missingInputsAreRejected() {
        givenUser("pierre@garage-a.fr", UserRole.GARAGE_OWNER, GARAGE_A);

        assertThat(validator.hasAccess(null, GARAGE_A)).isFalse();
        assertThat(validator.hasAccess(authentication("pierre@garage-a.fr"), null)).isFalse();

        Authentication notAuthenticated = new UsernamePasswordAuthenticationToken("pierre@garage-a.fr", null);
        assertThat(notAuthenticated.isAuthenticated()).isFalse();
        assertThat(validator.hasAccess(notAuthenticated, GARAGE_A)).isFalse();
    }

    private void givenUser(String email, UserRole role, UUID garageId) {
        Garage garage = null;
        if (garageId != null) {
            garage = Garage.builder().name("Garage " + garageId).build();
            garage.setId(garageId);
        }
        User user = User.builder().email(email).role(role).garage(garage).build();
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
    }

    private Authentication authentication(String email) {
        return new UsernamePasswordAuthenticationToken(email, null, java.util.List.of());
    }
}
