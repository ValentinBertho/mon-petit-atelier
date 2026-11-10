package com.monpetitatelier.service;

import com.monpetitatelier.util.LogMask;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LogMaskTest {

    @Test
    void anEmailKeepsOnlyItsFirstLetterAndDomain() {
        assertThat(LogMask.email("marie.dupont@email.fr")).isEqualTo("m***@email.fr");
        assertThat(LogMask.email("not-an-email")).isEqualTo("***");
        assertThat(LogMask.email(null)).isEqualTo("-");
    }

    @Test
    void aPhoneNumberKeepsOnlyItsLastTwoDigits() {
        assertThat(LogMask.phone("+33 6 12 34 56 78")).isEqualTo("***78");
        assertThat(LogMask.phone(null)).isEqualTo("-");
    }
}
