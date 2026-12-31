package com.example.PaymentService.Controller;


import com.example.PaymentService.Dto.PaymentPackage.PaymentPayLoad;
import com.example.PaymentService.Dto.PaymentResponseDto;
import com.example.PaymentService.Service.PaymentService;
import com.razorpay.RazorpayException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/payment")
@Slf4j
@Tag(name = "Payment APIs",description = "RestApis for managing Payment")
public class PaymentController {
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private ObjectMapper objectMapper;
    @Operation(summary = "Initial payment Api after orderPlace",description = "Give OrderId as a PathVariable and accessToken of User or Admin")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/initiate/{orderId}")
    public ResponseEntity<PaymentResponseDto> create(
            @PathVariable @NotNull @Positive Long orderId,
            @RequestHeader("X-Authenticated-User-Id") @NotNull @Positive Long userId,
            @RequestHeader("X-Authenticated-Email") @NotBlank @Email String email) throws RazorpayException {
        return ResponseEntity.ok().body(paymentService.create(orderId,userId,email));
    }

    //webhooks
    @Operation(summary = "Automatically call when an event occurs")
    @PostMapping("/webhooks")
    public ResponseEntity<Void> paymentWebhooks(@RequestBody String rawBody,
                                                @RequestHeader("X-Razorpay-Signature") String signature){
        log.info("WebHooks called..");
        try {
            PaymentPayLoad payload = objectMapper.readValue(rawBody, PaymentPayLoad.class);
            paymentService.verify(signature, rawBody, payload);
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid Razorpay webhook payload", exception);
        }


        return ResponseEntity.noContent().build();
    }
}
