package com.tdb.vazhipadu.temple.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateTempleRequest(
        @NotBlank(message = "Temple code is required")
        @Size(max = 40, message = "Temple code must be at most 40 characters")
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Temple code may only contain letters, digits, underscores, and hyphens")
        String code,

        @NotBlank(message = "Temple name is required")
        @Size(max = 160, message = "Temple name must be at most 160 characters")
        String name,

        @Size(max = 200, message = "Location must be at most 200 characters")
        String location
) {
}
