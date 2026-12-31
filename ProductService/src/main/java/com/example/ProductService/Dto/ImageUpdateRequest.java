package com.example.ProductService.Dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ImageUpdateRequest(
        @NotBlank(message = "Image URL is required")
        @Pattern(regexp = "(?i)^https?://\\S+$", message = "Image URL must start with http:// or https://")
        String imageUrl
) { }
