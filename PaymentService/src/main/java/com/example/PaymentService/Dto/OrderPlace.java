package com.example.PaymentService.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderPlace implements Serializable {
    @NotNull(message = "Order id is required")
    @Positive(message = "Order id must be positive")
    private Long orderId;
    private Long userId;
    @NotBlank(message = "Customer email is required")
    @Email(message = "Customer email must be valid")
    private String userEmail;
    @NotBlank(message = "Customer name is required")
    private String name;
    @NotNull(message = "Order total is required")
    @Positive(message = "Order total must be positive")
    private Double totalAmount;
    private String status;
    private LocalDateTime datetime;
    @NotEmpty(message = "Order must contain at least one item")
    private List<@Valid ItemDto> items;

    @Override
    public String toString() {
        return "OrderPlace{" +
                "orderId=" + orderId +
                ", userId=" + userId +
                ", userEmail='" + userEmail + '\'' +
                ", name='" + name + '\'' +
                ", totalAmount=" + totalAmount +
                ", status='" + status + '\'' +
                ", datetime=" + datetime +
                ", items=" + items +
                '}';
    }
}
