package com.monpetitatelier.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyMathLineTest {

    @Test
    void halfHourOfLabourIsBilledHalfTheRate() {
        assertThat(MoneyMath.lineHt(new BigDecimal("60.00"), new BigDecimal("0.5")))
                .isEqualByComparingTo("30.00");
    }

    @Test
    void fractionalQuantityIsRoundedToTheCent() {
        assertThat(MoneyMath.lineHt(new BigDecimal("45.00"), new BigDecimal("1.25")))
                .isEqualByComparingTo("56.25");
        assertThat(MoneyMath.lineHt(new BigDecimal("9.99"), new BigDecimal("0.33")))
                .isEqualByComparingTo("3.30");
    }
}
