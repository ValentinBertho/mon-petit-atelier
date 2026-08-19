package com.monpetitatelier.security;

import com.monpetitatelier.entity.User;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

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
                null
        );
    }

    /** Copie du principal marquée comme usurpée par {@code actorEmail}. */
    public UserPrincipal impersonatedBy(String actorEmail) {
        return new UserPrincipal(id, email, password, authorities, actorEmail);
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
        return true;
    }
}
