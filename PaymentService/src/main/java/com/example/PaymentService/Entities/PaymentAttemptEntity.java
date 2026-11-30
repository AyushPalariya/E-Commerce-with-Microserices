package com.example.PaymentService.Entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "payment_attempt", uniqueConstraints = @UniqueConstraint(columnNames = "raz_payment_id"))
@Data
@NoArgsConstructor
public class PaymentAttemptEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long orderId;
    private String razorpayOrderId;
    @Column(name = "raz_payment_id")
    private String razorpayPaymentId;
    private String method;
    private String status;
    private String errorCode;
    private String errorDescription;
    @CreationTimestamp
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
