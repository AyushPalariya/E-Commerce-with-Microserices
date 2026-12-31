package com.example.InventoryService.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.io.Serializable;

@Data
@NoArgsConstructor
public class SizeDto implements Serializable {
    @NotNull(message = "Size id is required")
    @Positive(message = "Size id must be positive")
    private Long sizeId;
    @NotBlank(message = "Size name is required")
    private String size;
    @NotNull(message = "Total quantity is required")
    @Positive(message = "Total quantity must be positive")
    private Long totalQuantity;
    private Long availableQuantity;
    private Long reservedQuantity;
    private Long soldQuantity;
}
