package com.monpetitatelier.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Origine d'une inscription : seules des valeurs connues ou courtes et sans adresse sont gardées. */
class SignupSourceTest {

    @Test
    @DisplayName("Réponse, précision, campagne et jeton d'essai sont filtrés")
    void sanitized() {
        assertThat(SignupSource.referral("word_of_mouth")).isEqualTo("word_of_mouth");
        assertThat(SignupSource.referral("<script>")).isNull();
        assertThat(SignupSource.referralOther("search", "Google")).isNull();
        assertThat(SignupSource.referralOther("other", "  Un client  ")).isEqualTo("Un client");
        assertThat(SignupSource.referralOther("other", "x".repeat(300))).hasSize(100);
        assertThat(SignupSource.campaign("Salon-Rennes")).isEqualTo("salon-rennes");
        assertThat(SignupSource.campaign("https://exemple.fr/page?x=1")).isNull();
        assertThat(SignupSource.token("abc")).isNull();
        assertThat(SignupSource.token("a1b2c3d4e5f6a7b8c9d0")).isEqualTo("a1b2c3d4e5f6a7b8c9d0");
        assertThat(SignupSource.label(null)).isEqualTo("Non renseignée");
    }
}
