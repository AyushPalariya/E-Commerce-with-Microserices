package com.example.ProductService.Dto;

import com.example.ProductService.Entities.Colors;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.example.ProductService.Entities.Gender;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class Product implements Serializable {
    private Long id;//include in response not in request
    @NotBlank(message = "Category is required")
    private String category;
    @NotBlank(message = "Description is required")
    private String description;
    @NotBlank(message = "Product name is required")
    private String name;
    @NotEmpty(message = "At least one color is required")
    private List<@NotNull @Valid ColorDto> colors;
    @DecimalMin(value = "0.0", message = "Average rating must be non-negative")
    private Double avgRating;
    @Pattern(regexp = "(?i)^(MALE|FEMALE|UNISEX|BOYS|GIRLS)$", message = "Gender is invalid")
    private String gender;
    @Min(value = 0, message = "Discount percentage must be at least 0")
    @Max(value = 100, message = "Discount percentage must be at most 100")
    private Long discountPercentage;
    private Boolean onSale;//not include in request
}
