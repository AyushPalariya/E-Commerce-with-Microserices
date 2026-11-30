package com.example.PaymentService.Repository;

import com.example.PaymentService.Entities.PaymentAttemptEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentAttemptRepo extends JpaRepository<PaymentAttemptEntity, Long> {
    Optional<PaymentAttemptEntity> findByRazorpayPaymentId(String razorpayPaymentId);
}
