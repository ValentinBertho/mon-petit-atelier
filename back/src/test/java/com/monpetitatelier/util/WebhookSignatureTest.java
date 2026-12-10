package com.monpetitatelier.util;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookSignatureTest {

    private static final String SECRET = "whsec_" + Base64.getEncoder().encodeToString("un-secret-de-test-assez-long".getBytes());
    private static final String BODY = "{\"type\":\"email.received\",\"data\":{\"email_id\":\"abc\"}}";

    @Test
    void aSignatureMadeWithTheSecretIsAccepted() throws Exception {
        long now = 1_765_000_000L;
        String sig = WebhookSignature.sign(SECRET, "msg_1", String.valueOf(now), BODY);
        assertThat(WebhookSignature.isValid(SECRET, "msg_1", String.valueOf(now), "v1,AAAA " + sig, BODY, now)).isTrue();
    }

    @Test
    void aTamperedBodyAnOldTimestampOrNoSecretAreRefused() throws Exception {
        long now = 1_765_000_000L;
        String sig = WebhookSignature.sign(SECRET, "msg_1", String.valueOf(now), BODY);
        assertThat(WebhookSignature.isValid(SECRET, "msg_1", String.valueOf(now), sig, BODY + " ", now)).isFalse();
        assertThat(WebhookSignature.isValid(SECRET, "msg_1", String.valueOf(now), sig, BODY, now + 3600)).isFalse();
        assertThat(WebhookSignature.isValid("", "msg_1", String.valueOf(now), sig, BODY, now)).isFalse();
        assertThat(WebhookSignature.isValid(SECRET, "msg_1", String.valueOf(now), null, BODY, now)).isFalse();
    }
}
