package com.example.OrderService.Repository;

import com.example.OrderService.Dto.PaymentResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "PAYMENTSERVICE")
public interface PaymentClient {
    @GetMapping("/payment/initiate/{orderId}")
    ResponseEntity<PaymentResponseDto> initiatePayment(
            @PathVariable("orderId") Long orderId,
            @RequestHeader("X-Authenticated-User-Id") Long userId,
            @RequestHeader("X-Authenticated-Email") String email);
}
