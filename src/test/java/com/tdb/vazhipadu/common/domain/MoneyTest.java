package com.tdb.vazhipadu.common.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void convertsRupeesToExactPaiseAndBack() {
        Money amount = Money.ofRupees(new BigDecimal("33.33"));
        assertThat(amount.paise()).isEqualTo(3333L);
        assertThat(amount.toRupees()).isEqualByComparingTo(new BigDecimal("33.33"));
        assertThat(amount.toRupees().scale()).isEqualTo(2);
    }

    @Test
    void supportsExactArithmeticWithoutFloatingPointDrift() {
        Money pushpanjali = Money.ofRupees(new BigDecimal("30"));
        Money archana = Money.ofRupees(new BigDecimal("50"));

        Money total = pushpanjali.multiply(2).plus(archana.multiply(1));

        assertThat(total.paise()).isEqualTo(11000L);
        assertThat(total.toRupees()).isEqualByComparingTo(new BigDecimal("110.00"));
    }

    @Test
    void rejectsSubPaisaPrecision() {
        assertThatThrownBy(() -> Money.ofRupees(new BigDecimal("10.005")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("more than 2 decimal places");
    }

    @Test
    void rejectsNegativeAmounts() {
        assertThatThrownBy(() -> Money.ofPaise(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Money.ofRupees(new BigDecimal("-0.01")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void detectsIntegerOverflow() {
        Money nearMax = Money.ofPaise(Long.MAX_VALUE);
        assertThatThrownBy(() -> nearMax.plus(Money.ofPaise(1)))
                .isInstanceOf(ArithmeticException.class);
    }
}
