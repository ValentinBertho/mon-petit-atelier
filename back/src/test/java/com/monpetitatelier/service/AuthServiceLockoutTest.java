package com.monpetitatelier.service;

import com.monpetitatelier.exception.TooManyLoginAttemptsException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The login path consults the lock before the password, and counts each wrong password. */
@ExtendWith(MockitoExtension.class)
class AuthServiceLockoutTest {

    private static final String EMAIL = "pierre.martin@monpetitatelier.fr";

    @Mock private AuthenticationManager authenticationManager;
    @Mock private LoginAttemptService loginAttemptService;
    @InjectMocks private AuthService authService;

    @Test
    void aLockedAccountIsRefusedWithoutCheckingThePassword() {
        doThrow(new TooManyLoginAttemptsException(900)).when(loginAttemptService).assertNotLocked(EMAIL);

        assertThatThrownBy(() -> authService.login(EMAIL, "le-bon-mot-de-passe"))
                .isInstanceOf(TooManyLoginAttemptsException.class);
        verify(authenticationManager, never()).authenticate(any());
    }

    @Test
    void aWrongPasswordIsCounted() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> authService.login(EMAIL, "faux")).isInstanceOf(BadCredentialsException.class);
        verify(loginAttemptService).recordFailure(EMAIL);
        verify(loginAttemptService, never()).recordSuccess(any());
    }
}
