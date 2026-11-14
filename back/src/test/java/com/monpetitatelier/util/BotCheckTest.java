package com.monpetitatelier.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BotCheckTest {

    @Test
    void aHumanPassesAndARobotDoesNot() {
        assertThat(BotCheck.looksAutomated("", "12000")).isFalse();
        assertThat(BotCheck.looksAutomated(null, null)).isFalse();
        assertThat(BotCheck.looksAutomated("http://spam", "12000")).isTrue();
        assertThat(BotCheck.looksAutomated(null, "900")).isTrue();
        assertThat(BotCheck.looksAutomated(null, "abc")).isTrue();
    }
}
