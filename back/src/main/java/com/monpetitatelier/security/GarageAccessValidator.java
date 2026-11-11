package com.monpetitatelier.security;

import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("garageAccessValidator")
@RequiredArgsConstructor
public class GarageAccessValidator {

    /**
     * Expression réservée au propriétaire de l'atelier (et à l'admin plateforme) pour une route
     * dont la variable de chemin s'appelle {@code garageId}. {@code hasAccess} ne regarde que
     * l'atelier, pas le rôle : sans cette expression, un mécanicien a les droits du patron.
     *
     * <p>Une {@code @PreAuthorize} de méthode remplace celle de la classe : l'expression rappelle
     * donc {@code hasAccess}, sinon la route ne serait plus cloisonnée par atelier.
     */
    public static final String OWNER_OF_GARAGE =
            "hasAnyRole('GARAGE_OWNER','ADMIN') and @garageAccessValidator.hasAccess(authentication, #garageId)";

    private final UserRepository userRepository;

    /** Gérant ou admin : les seuls à voir les montants (chiffre d'affaires, impayés, factures). */
    public static boolean canSeeFinance(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_GARAGE_OWNER".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
    }

    public boolean hasAccess(Authentication authentication, UUID garageId) {
        if (authentication == null || !authentication.isAuthenticated() || garageId == null) return false;
        String email = authentication.getName();
        return userRepository.findByEmail(email)
                .map(user -> user.getRole() == UserRole.ADMIN
                        || (user.getGarage() != null && user.getGarage().getId().equals(garageId)))
                .orElse(false);
    }
}
