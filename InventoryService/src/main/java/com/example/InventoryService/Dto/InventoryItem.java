package com.example.InventoryService.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventoryItem {

    @NotNull(message = "Product id is required")
    @Positive(message = "Product id must be positive")
    private Long productId;
    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be positive")
    private Long quantities;
    @NotBlank(message = "Size is required")
    private String size;
    @NotBlank(message = "Color is required")
    private String color;
}
