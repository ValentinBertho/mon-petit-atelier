package com.monpetitatelier.util;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/** Codes TOTP : vecteurs officiels de la RFC 6238, fenêtre de tolérance et rejeu. */
class TotpTest {

    /** Secret ASCII « 12345678901234567890 » de l'annexe B de la RFC 6238. */
    private static final String RFC_SECRET =
            Totp.base32Encode("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

    @Test
    void producesTheRfc6238ReferenceCodes() {
        assertThat(RFC_SECRET).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        // L'annexe donne 8 chiffres (94287082, 07081804, 89005924) ; les applications en affichent 6.
        assertThat(Totp.codeAt(RFC_SECRET, Totp.stepAt(59))).isEqualTo("287082");
        assertThat(Totp.codeAt(RFC_SECRET, Totp.stepAt(1111111109))).isEqualTo("081804");
        assertThat(Totp.codeAt(RFC_SECRET, Totp.stepAt(1234567890))).isEqualTo("005924");
    }

    @Test
    void acceptsOneStepOfClockDriftButNotTwo() {
        long now = 1_700_000_000L;
        long step = Totp.stepAt(now);

        assertThat(Totp.matchingStep(RFC_SECRET, Totp.codeAt(RFC_SECRET, step - 1), now, null))
                .hasValue(step - 1);
        assertThat(Totp.matchingStep(RFC_SECRET, Totp.codeAt(RFC_SECRET, step + 1), now, null))
                .hasValue(step + 1);
        assertThat(Totp.matchingStep(RFC_SECRET, Totp.codeAt(RFC_SECRET, step - 2), now, null)).isEmpty();
    }

    @Test
    void aCodeAlreadyUsedIsRefused() {
        long now = 1_700_000_000L;
        long step = Totp.stepAt(now);
        String code = Totp.codeAt(RFC_SECRET, step);

        assertThat(Totp.matchingStep(RFC_SECRET, code, now, step - 1)).hasValue(step);
        assertThat(Totp.matchingStep(RFC_SECRET, code, now, step)).isEmpty();
    }

    @Test
    void toleratesSpacesAndRejectsAnythingButSixDigits() {
        long now = 1_700_000_000L;
        String code = Totp.codeAt(RFC_SECRET, Totp.stepAt(now));

        assertThat(Totp.matchingStep(RFC_SECRET, code.substring(0, 3) + " " + code.substring(3), now, null))
                .isPresent();
        assertThat(Totp.matchingStep(RFC_SECRET, "12345", now, null)).isEmpty();
        assertThat(Totp.matchingStep(RFC_SECRET, "abcdef", now, null)).isEmpty();
        assertThat(Totp.matchingStep(RFC_SECRET, null, now, null)).isEmpty();
    }

    @Test
    void newSecretsRoundTripThroughBase32() {
        String secret = Totp.newSecret();
        assertThat(secret).hasSize(32).matches("[A-Z2-7]+");
        assertThat(Totp.base32Encode(Totp.base32Decode(secret))).isEqualTo(secret);
        assertThat(Totp.otpauthUri("Mon Petit Atelier", "admin@exemple.fr", secret))
                .startsWith("otpauth://totp/Mon%20Petit%20Atelier:admin%40exemple.fr?secret=" + secret);
    }
}
