package com.kazim.urlshortener.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUrlRequest(
        @NotBlank(message = "originalUrl is required")
        String originalUrl,

        @Size(min = 3, max = 32, message = "customAlias must be 3-32 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_-]+$", message = "customAlias may only contain letters, numbers, hyphens, and underscores")
        String customAlias,

        @Min(value = 1, message = "expiresInDays must be at least 1")
        @Max(value = 3650, message = "expiresInDays must be at most 3650")
        Integer expiresInDays
) {
}
