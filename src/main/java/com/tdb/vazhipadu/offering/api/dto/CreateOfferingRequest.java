package com.tdb.vazhipadu.offering.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateOfferingRequest(
        @NotBlank(message = "Offering name is required")
        @Size(max = 120, message = "Offering name must be at most 120 characters")
        String name,

        @NotNull(message = "Offering price is required")
        @DecimalMin(value = "0.01", message = "Offering price must be at least 0.01 INR")
        @Digits(integer = 10, fraction = 2, message = "Offering price can have at most 2 decimal places")
        BigDecimal price,

        Boolean active,

        @Min(value = 1, message = "Daily limit must be at least 1 when specified")
        Integer dailyLimit
) {

    public boolean resolvedActive() {
        return active == null || active;
    }
}
