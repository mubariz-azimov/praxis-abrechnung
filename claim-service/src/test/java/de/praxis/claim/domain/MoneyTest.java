package de.praxis.claim.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void addsAndMultipliesInCents() {
        assertThat(Money.ofCents(1234).times(3).plus(Money.ofCents(6))).isEqualTo(Money.ofCents(3708));
    }

    @Test
    void rejectsNegativeAmounts() {
        assertThatThrownBy(() -> Money.ofCents(-1)).isInstanceOf(DomainValidationException.class);
    }

    @Test
    void detectsOverflow() {
        assertThatThrownBy(() -> Money.ofCents(Long.MAX_VALUE).times(2)).isInstanceOf(ArithmeticException.class);
    }
}
