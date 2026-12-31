package com.example.ProductService.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

@Data
@NoArgsConstructor
public class SizeDto implements Serializable {
    private Long sizeId;//include in response
    @NotBlank(message = "Size name is required")
    private String size;
    @Positive(message = "Size amount must be positive")
    private Double amount;
}
