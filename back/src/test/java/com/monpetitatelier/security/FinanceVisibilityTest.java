package com.monpetitatelier.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Les montants (chiffre d'affaires, impayés, factures) ne sont pas montrés au mécanicien. */
class FinanceVisibilityTest {

    private static Authentication withRole(String role) {
        return new UsernamePasswordAuthenticationToken("u", "n/a", List.of(new SimpleGrantedAuthority(role)));
    }

    @Test
    @DisplayName("Gérant et admin voient les montants, mécanicien, client et anonyme non")
    void onlyOwnerAndAdminSeeFinance() {
        assertThat(GarageAccessValidator.canSeeFinance(withRole("ROLE_GARAGE_OWNER"))).isTrue();
        assertThat(GarageAccessValidator.canSeeFinance(withRole("ROLE_ADMIN"))).isTrue();
        assertThat(GarageAccessValidator.canSeeFinance(withRole("ROLE_MECHANIC"))).isFalse();
        assertThat(GarageAccessValidator.canSeeFinance(withRole("ROLE_CLIENT"))).isFalse();
        assertThat(GarageAccessValidator.canSeeFinance(null)).isFalse();
    }
}
