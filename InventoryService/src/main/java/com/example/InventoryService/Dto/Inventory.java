package com.example.InventoryService.Dto;

import lombok.Data;
import lombok.AllArgsConstructor;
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
@AllArgsConstructor
public class Inventory implements Serializable {
    //include all in response when getAllStock of productId
    private Long id;//include in response
    //include in request when adding upto totalQuantity
    //include in request when getStock upto productId
    @NotBlank(message = "Product name is required")
    private String name;
    @NotNull(message = "Product id is required")
    @Positive(message = "Product id must be positive")
    private Long productId;
    private String gender;
    @NotEmpty(message = "At least one color is required")
    private List<@NotNull @Valid ColorDto> colors;

}
