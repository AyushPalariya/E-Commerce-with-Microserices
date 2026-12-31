package com.example.PaymentService.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderPaymentEmail {
    @NotBlank(message = "Razorpay order id is required")
    private String orderId;
    @NotBlank(message = "Razorpay payment id is required")
    private String paymentId;
    @NotNull(message = "Order details are required")
    @Valid
    private OrderPlace order;
}
