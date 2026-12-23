package com.tdb.vazhipadu.order.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record CreateOrderRequest(
        @NotBlank(message = "Devotee name is required")
        @Size(max = 120, message = "Devotee name must be at most 120 characters")
        String devoteeName,

        @NotBlank(message = "Devotee phone number is required")
        @Size(max = 20, message = "Devotee phone number must be at most 20 characters")
        String devoteePhone,

        @NotBlank(message = "Birth star (nakshatra) is required")
        @Size(max = 40, message = "Birth star must be at most 40 characters")
        String birthStar,

        @NotNull(message = "Offering date is required")
        LocalDate offeringDate,

        @NotEmpty(message = "At least one offering item is required")
        @Valid
        List<OrderItemRequest> items
) {
}
