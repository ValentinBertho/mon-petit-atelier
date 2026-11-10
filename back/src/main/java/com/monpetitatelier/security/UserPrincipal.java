package com.monpetitatelier.security;

import com.monpetitatelier.entity.User;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@AllArgsConstructor
@Getter
public class UserPrincipal implements UserDetails {

    private final UUID id;
    private final String email;
    private final String password;
    private final Collection<? extends GrantedAuthority> authorities;

    /**
     * E-mail de l'administrateur à l'origine d'une session « voir en tant que », {@code null} pour
     * une session normale. Sert au bandeau du front, au journal d'audit et au garde-fou
     * {@code ImpersonationGuardInterceptor}.
     */
    private final String impersonatedBy;

    /** Reflète {@code users.enabled} : un compte désactivé ne s'authentifie plus, ni par mot de passe ni par jeton. */
    private final boolean enabled;

    /** Dernier changement de mot de passe ({@code null} si jamais changé). */
    private final LocalDateTime credentialsChangedAt;

    /** Principal actif, sans date de changement de mot de passe (usage dans les tests). */
    public UserPrincipal(UUID id, String email, String password,
                         Collection<? extends GrantedAuthority> authorities, String impersonatedBy) {
        this(id, email, password, authorities, impersonatedBy, true, null);
    }

    /**
     * Creates a UserPrincipal from a User entity.
     */
    public static UserPrincipal create(User user) {
        List<GrantedAuthority> authorities = List.of(
                new SimpleGrantedAuthority("ROLE_" + user.getRole().name())
        );

        return new UserPrincipal(
                user.getId(),
                user.getEmail(),
                user.getPassword(),
                authorities,
                null,
                user.isEnabled(),
                user.getCredentialsChangedAt()
        );
    }

    /** Copie du principal marquée comme usurpée par {@code actorEmail}. */
    public UserPrincipal impersonatedBy(String actorEmail) {
        return new UserPrincipal(id, email, password, authorities, actorEmail, enabled, credentialsChangedAt);
    }

    public boolean isImpersonated() {
        return impersonatedBy != null;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Un jeton émis avant le dernier changement de mot de passe n'est plus valable. Comparaison à la
     * seconde : le claim {@code iat} d'un JWT est tronqué à la seconde, un jeton émis juste après le
     * changement dans la même seconde doit rester valable.
     */
    public boolean acceptsTokenIssuedAt(java.time.Instant issuedAt) {
        if (credentialsChangedAt == null) return true;
        if (issuedAt == null) return false;
        long changedAt = credentialsChangedAt.atZone(java.time.ZoneId.systemDefault()).toEpochSecond();
        return issuedAt.getEpochSecond() >= changedAt;
    }
}
