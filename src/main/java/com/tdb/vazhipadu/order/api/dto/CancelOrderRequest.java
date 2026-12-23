package com.tdb.vazhipadu.order.api.dto;

import jakarta.validation.constraints.Size;

public record CancelOrderRequest(
        @Size(max = 250, message = "Cancellation reason must be at most 250 characters")
        String reason
) {
}
