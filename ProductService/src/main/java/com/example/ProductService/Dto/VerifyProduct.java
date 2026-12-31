package com.example.ProductService.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
@NoArgsConstructor

public class VerifyProduct {
    @NotNull(message = "Product id is required")
    @Positive(message = "Product id must be positive")
    private Long id;
    @NotBlank(message = "Product name is required")
    private String name;

    public VerifyProduct(Long id, String name) {
        this.id = id;
        this.name = name;
    }
}
