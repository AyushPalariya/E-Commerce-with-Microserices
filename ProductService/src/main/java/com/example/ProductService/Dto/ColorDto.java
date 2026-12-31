package com.example.ProductService.Dto;

import com.example.ProductService.Entities.Sizes;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;
import java.util.Set;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
@Data
@NoArgsConstructor
public class ColorDto implements Serializable {
    private Long colorId;//include in response
    @NotBlank(message = "Color name is required")
    private String color;
    @NotNull(message = "Color sequence is required")
    @Positive(message = "Color sequence must be positive")
    private Long colorOrderSequence;
    @NotBlank(message = "Image URL is required")
    @Pattern(regexp = "(?i)^https?://\\S+$", message = "Image URL must start with http:// or https://")
    private String images;
    @NotEmpty(message = "At least one size is required")
    private List<@NotNull @Valid SizeDto> sizes;

}
