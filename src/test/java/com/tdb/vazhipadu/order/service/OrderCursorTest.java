package com.tdb.vazhipadu.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class OrderCursorTest {

    @Test
    void encodesAndDecodesCursorLosslessly() {
        Instant timestamp = Instant.parse("2026-12-23T06:15:30.123456Z");
        OrderCursor original = new OrderCursor(timestamp, 42L);

        String encoded = original.encode();
        OrderCursor decoded = OrderCursor.decode(encoded);

        assertThat(decoded).isEqualTo(original);
    }

    @Test
    void rejectsMalformedCursor() {
        assertThatThrownBy(() -> OrderCursor.decode("not-a-valid-cursor!!!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid pagination cursor");
    }
}
