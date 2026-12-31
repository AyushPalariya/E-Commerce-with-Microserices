package com.example.OrderService.Dto;

import com.example.OrderService.Entities.OrderItem;
import com.example.OrderService.Entities.Status;
import jakarta.persistence.CascadeType;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderPlace implements Serializable {
    private Long orderId;//include in response
    private Long userId;//include in response
    private String userEmail;//include in response
    @NotBlank(message = "Customer name is required")
    private String name;
    private Double totalAmount;//include in response
    private String status;//include in response
    private LocalDateTime datetime;//include in response
    @NotEmpty(message = "At least one order item is required")
    private List<@NotNull @Valid ItemDto> items;
    private PaymentResponseDto paymentResponse;

}
