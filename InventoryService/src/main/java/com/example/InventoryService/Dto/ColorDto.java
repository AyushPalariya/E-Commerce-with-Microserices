package com.example.InventoryService.Dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.io.Serializable;
import java.util.List;

@Data
@NoArgsConstructor
public class ColorDto implements Serializable {
    @NotNull(message = "Color id is required")
    @Positive(message = "Color id must be positive")
    private Long colorId;
    @NotBlank(message = "Color name is required")
    private String color;
    private String images;
    @NotEmpty(message = "Each color must have at least one size")
    private List<@NotNull @Valid SizeDto> sizes;
}
