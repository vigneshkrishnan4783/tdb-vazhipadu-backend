package com.tdb.vazhipadu.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tdb.vazhipadu.common.exception.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

class NakshatraTest {

    @Test
    void parsesMalayalamAndSanskritAliasesCaseInsensitively() {
        assertThat(Nakshatra.parse("Rohini")).isEqualTo(Nakshatra.ROHINI);
        assertThat(Nakshatra.parse("  ashwini ")).isEqualTo(Nakshatra.ASHWATHI);
        assertThat(Nakshatra.parse("Ashwathi")).isEqualTo(Nakshatra.ASHWATHI);
        assertThat(Nakshatra.parse("Shravana")).isEqualTo(Nakshatra.THIRUVONAM);
        assertThat(Nakshatra.parse("Thiruvonam")).isEqualTo(Nakshatra.THIRUVONAM);
        assertThat(Nakshatra.parse("Purva Phalguni")).isEqualTo(Nakshatra.POORAM);
    }

    @Test
    void rejectsUnknownBirthStar() {
        assertThatThrownBy(() -> Nakshatra.parse("Polaris"))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("Unrecognized birth star");
    }
}
