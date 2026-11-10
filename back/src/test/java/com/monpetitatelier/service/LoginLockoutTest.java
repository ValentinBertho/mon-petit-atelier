package com.monpetitatelier.service;

import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.TooManyLoginAttemptsException;
import com.monpetitatelier.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Cinq mots de passe faux de suite verrouillent la connexion par mot de passe pendant 15 minutes.
 * Le limiteur de débit compte par adresse IP : sans ce verrou, changer d'adresse suffisait à
 * essayer des mots de passe sur un même compte sans limite.
 */
class LoginLockoutTest {

    private static final String EMAIL = "pierre.martin@monpetitatelier.fr";
    private static final Instant T0 = Instant.parse("2026-11-10T09:00:00Z");

    private final UserRepository userRepository = mock(UserRepository.class);
    private final LoginAttemptService service = new LoginAttemptService(userRepository);
    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder().email(EMAIL).role(UserRole.GARAGE_OWNER).enabled(true).build();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        at(T0);
    }

    @Test
    @DisplayName("Quatre échecs ne verrouillent pas, le cinquième verrouille")
    void fifthFailureLocks() {
        for (int i = 0; i < 4; i++) service.recordFailure(EMAIL);
        assertThatCode(() -> service.assertNotLocked(EMAIL)).doesNotThrowAnyException();

        service.recordFailure(EMAIL);

        assertThatThrownBy(() -> service.assertNotLocked(EMAIL))
                .isInstanceOf(TooManyLoginAttemptsException.class)
                .satisfies(e -> assertThat(((TooManyLoginAttemptsException) e).getRetryAfterSeconds())
                        .isEqualTo(15 * 60));
    }

    @Test
    @DisplayName("Le verrou se lève seul au bout de 15 minutes")
    void lockExpires() {
        for (int i = 0; i < 5; i++) service.recordFailure(EMAIL);

        at(T0.plusSeconds(14 * 60));
        assertThatThrownBy(() -> service.assertNotLocked(EMAIL)).isInstanceOf(TooManyLoginAttemptsException.class);

        at(T0.plusSeconds(15 * 60 + 1));
        assertThatCode(() -> service.assertNotLocked(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Une connexion réussie remet le compteur à zéro")
    void successResetsTheCount() {
        for (int i = 0; i < 4; i++) service.recordFailure(EMAIL);
        service.recordSuccess(EMAIL);
        service.recordFailure(EMAIL);

        assertThat(user.getFailedLoginAttempts()).isEqualTo(1);
        assertThatCode(() -> service.assertNotLocked(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Un e-mail inconnu ne lève rien et n'écrit rien")
    void unknownEmailIsIgnored() {
        assertThatCode(() -> {
            service.recordFailure("inconnu@example.fr");
            service.assertNotLocked("inconnu@example.fr");
        }).doesNotThrowAnyException();
    }

    private void at(Instant instant) {
        service.setClock(Clock.fixed(instant, ZoneId.of("Europe/Paris")));
    }
}
