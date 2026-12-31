package com.example.PaymentService.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ItemDto implements Serializable {
    private Long id;
    private Long product_id;
    private String product_name;
    @Positive(message = "Item quantity must be positive")
    private int quantities;
    private double subAmount;
    private double perAmount;
    @NotBlank(message = "Item color is required")
    private String color;
    @NotBlank(message = "Item size is required")
    private String size;
}
