package com.example.OrderService.Dto;

import com.example.OrderService.Entities.OrderEntity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ItemDto implements Serializable {
    private Long id;//include in response
    @NotNull(message = "Product id is required")
    @Positive(message = "Product id must be positive")
    private Long product_id;
    private String product_name;//include in response
    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be positive")
    private Long quantities;
    private Double subAmount;//include in response
    private Double perAmount;//include in response
    @NotBlank(message = "Color is required")
    private String color;
    @NotBlank(message = "Size is required")
    private String size;
}
