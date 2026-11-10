package com.monpetitatelier.service;

import com.monpetitatelier.entity.User;
import com.monpetitatelier.exception.TooManyLoginAttemptsException;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.util.LogMask;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Locks a password login for a while after several wrong passwords in a row.
 *
 * <p>The rate limiter counts per IP address; this counts per account, so changing address does
 * not give an attacker more tries. While the lock holds, the password is not even checked: a
 * right guess during the lock reveals nothing. Sessions already open are not affected.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LoginAttemptService {

    private final UserRepository userRepository;
    private Clock clock = Clock.systemDefaultZone();

    @Value("${app.security.login.max-attempts:5}")
    private int maxAttempts = 5;

    @Value("${app.security.login.lock-minutes:15}")
    private long lockMinutes = 15;

    void setClock(Clock clock) {
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public void assertNotLocked(String email) {
        userRepository.findByEmail(email).ifPresent(user -> {
            LocalDateTime now = LocalDateTime.now(clock);
            if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
                throw new TooManyLoginAttemptsException(
                        Math.max(1, Duration.between(now, user.getLockedUntil()).toSeconds()));
            }
        });
    }

    /** Own transaction: the failed login that calls it ends in an exception. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String email) {
        userRepository.findByEmail(email).ifPresent(user -> {
            int attempts = user.getFailedLoginAttempts() + 1;
            if (attempts >= maxAttempts) {
                user.setLockedUntil(LocalDateTime.now(clock).plusMinutes(lockMinutes));
                user.setFailedLoginAttempts(0);
                log.warn("[AUTH] Compte verrouillé {} min après {} échecs → {}",
                        lockMinutes, attempts, LogMask.email(email));
            } else {
                user.setFailedLoginAttempts(attempts);
            }
            userRepository.save(user);
        });
    }

    @Transactional
    public void recordSuccess(String email) {
        userRepository.findByEmail(email).ifPresent(user -> {
            if (user.getFailedLoginAttempts() == 0 && user.getLockedUntil() == null) return;
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
            userRepository.save(user);
        });
    }
}
