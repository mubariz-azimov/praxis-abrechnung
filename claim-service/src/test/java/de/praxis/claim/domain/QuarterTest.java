package de.praxis.claim.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuarterTest {

    @Test
    void parsesAndKnowsItsBoundaries() {
        Quarter quarter = Quarter.parse("2026-Q4");

        assertThat(quarter.start()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(quarter.end()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(quarter).hasToString("2026-Q4");
    }

    @Test
    void containsIsInclusiveOnBothEnds() {
        Quarter quarter = Quarter.parse("2026-Q1");

        assertThat(quarter.contains(LocalDate.of(2026, 1, 1))).isTrue();
        assertThat(quarter.contains(LocalDate.of(2026, 3, 31))).isTrue();
        assertThat(quarter.contains(LocalDate.of(2026, 4, 1))).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-Q5", "2026Q1", "26-Q1", ""})
    void rejectsInvalidFormat(String value) {
        assertThatThrownBy(() -> Quarter.parse(value)).isInstanceOf(DomainValidationException.class);
    }
}
