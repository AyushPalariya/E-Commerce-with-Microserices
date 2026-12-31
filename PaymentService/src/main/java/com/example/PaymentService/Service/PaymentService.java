package com.example.PaymentService.Service;

import com.example.PaymentService.Dto.*;
import com.example.PaymentService.Dto.PaymentPackage.PaymentPayLoad;
import com.example.PaymentService.Dto.PaymentPackage.Payload;
import com.example.PaymentService.Dto.PaymentPackage.Payment;
import com.example.PaymentService.Dto.PaymentPackage.Entity;
import com.example.PaymentService.Entities.PaymentEntity;
import com.example.PaymentService.Entities.PaymentAttemptEntity;
import com.example.PaymentService.Entities.Status;
import com.example.PaymentService.GlobalException.BadRequestExceptionClass;
import com.example.PaymentService.GlobalException.RazorpayExceptionClass;
import com.example.PaymentService.Repository.PaymentRepo;
import com.example.PaymentService.Repository.PaymentAttemptRepo;
import com.example.PaymentService.Repository.OrderClientInterface;
import com.example.PaymentService.Repository.InventoryClient;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import feign.FeignException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.List;
import java.util.Set;
import java.util.Optional;
import java.util.Locale;
import java.util.UUID;

@Service
@Slf4j
public class PaymentService {
    @Autowired
    private KafkaTemplate<String, Object> template;
    @Autowired
    private Validator validator;
    @Value("${kafka.topic.order}")
    private String topic;
    @Value("${kafka.topic.payment-compensation:payment-compensation}")
    private String paymentCompensationTopic;
    @Autowired
    private CacheService cacheService;
    @Autowired
    private RazorpayClient razorpayClient;
    @Autowired
    private PaymentRepo paymentRepo;
    @Autowired
    private PaymentAttemptRepo paymentAttemptRepo;
    @Autowired
    private OrderClientInterface orderClient;
    @Autowired
    private InventoryClient inventoryClient;
    @Value("${razorpay.key.id}")
    private String keyId;
    @Value("${razorpay.webhook.secret:}")
    private String webhookSecret;

    @Transactional
    public PaymentResponseDto create(Long orderId, Long userId, String email) throws RazorpayException {
        OrderPlace paymentOrder = cacheService.putOrderPlace(orderId, new UserDetailsDto(email.trim(), userId));
        if (paymentOrder == null || paymentOrder.getTotalAmount() == null
                || !Double.isFinite(paymentOrder.getTotalAmount()) || paymentOrder.getTotalAmount() <= 0) {
            throw new BadRequestExceptionClass("Order was not found, is not payable, or has an invalid amount");
        }

        Optional<PaymentEntity> existing = paymentRepo.findByOrderId(orderId);
        if (existing.isPresent()) {
            PaymentEntity payment = existing.get();
            if (payment.getStatus() == Status.SUCCESS)
                throw new RazorpayExceptionClass("Payment already done for this order!");
            if (payment.getStatus() != Status.PENDING)
                throw new BadRequestExceptionClass("Payment for this order is no longer pending");
            inventoryClient.markPaymentStarted(orderId);
            return new PaymentResponseDto(payment.getRaz_order_id(), payment.getAmount() * 100, keyId);
        }

        long amountInPaise = Math.round(paymentOrder.getTotalAmount() * 100);
        if (amountInPaise <= 0) throw new BadRequestExceptionClass("Order amount is too small to charge");
        boolean paymentStarted = false;
        try {
            inventoryClient.markPaymentStarted(orderId);
            paymentStarted = true;
            JSONObject order = new JSONObject();
            order.put("amount", amountInPaise);
            order.put("currency", "INR");
            order.put("receipt", "txn_" + UUID.randomUUID());
            Order orderDetails = razorpayClient.orders.create(order);
            String razorpayOrderId = orderDetails.get("id");
            if (razorpayOrderId == null || razorpayOrderId.isBlank())
                throw new RazorpayExceptionClass("Razorpay did not return an order id");

            PaymentEntity payment = new PaymentEntity(orderId, razorpayOrderId,
                    amountInPaise / 100.0, Status.PENDING, email.trim(), userId);
            payment.setExpiresAt(LocalDateTime.now().plusMinutes(10));
            PaymentEntity saved = paymentRepo.save(payment);
            log.info("Created pending payment for orderId {} with Razorpay order {}", orderId, razorpayOrderId);
            return new PaymentResponseDto(razorpayOrderId, (double) amountInPaise, keyId);
        } catch (RazorpayException | RuntimeException exception) {
            if (paymentStarted) {
                try {
                    inventoryClient.clearPaymentStarted(orderId);
                } catch (Exception clearException) {
                    exception.addSuppressed(clearException);
                    log.error("Unable to clear payment-started marker for orderId {}", orderId, clearException);
                }
            }
            throw exception;
        }
    }

    @Transactional
    @Scheduled(fixedDelayString = "${payment.expiration-check-ms:30000}")
    public void expirePendingPayments() {
        List<PaymentEntity> expired = paymentRepo.findByStatusAndExpiresAtLessThanEqual(Status.PENDING, LocalDateTime.now());
        for (PaymentEntity payment : expired) {
            try {
                // Publish before changing state so a broker failure leaves the payment retryable.
                publishPaymentFailureCompensation(payment.getOrderId(), "PAYMENT_TIMEOUT");
                payment.setStatus(Status.EXPIRED);
                payment.setUpdatedAt(LocalDateTime.now());
                paymentRepo.save(payment);
            } catch (Exception exception) {
                log.error("Could not expire payment for order {}; it will be retried", payment.getOrderId(), exception);
            }
        }
    }

    @Transactional
    public void reconcileUnresolvedPayments() {
        List<PaymentEntity> unresolved = paymentRepo.findByStatusIn(
                List.of(Status.PENDING, Status.FAILED, Status.EXPIRED, Status.REFUND_REQUIRED));
        for (PaymentEntity payment : unresolved) {
            try {
                List<com.razorpay.Payment> razorpayPayments = razorpayClient.orders.fetchPayments(payment.getRaz_order_id());
                com.razorpay.Payment captured = razorpayPayments.stream()
                        .filter(candidate -> "captured".equalsIgnoreCase(candidate.get("status")))
                        .findFirst().orElse(null);
                if (captured != null) {
                    processReconciledPayment(payment, captured, "captured");
                    continue;
                }
                for (com.razorpay.Payment candidate : razorpayPayments) {
                    String status = candidate.get("status");
                    if ("failed".equalsIgnoreCase(status)) processReconciledPayment(payment, candidate, status);
                }
            } catch (Exception exception) {
                log.warn("Payment reconciliation failed for internal order {}", payment.getOrderId(), exception);
            }
        }
    }

    private void processReconciledPayment(PaymentEntity payment, com.razorpay.Payment providerPayment, String status) {
        Entity entity = new Entity();
        entity.setId(providerPayment.get("id"));
        entity.setOrder_id(payment.getRaz_order_id());
        entity.setStatus(status);
        entity.setMethod(providerPayment.get("method"));
        entity.setError_code(providerPayment.get("error_code"));
        entity.setError_description(providerPayment.get("error_description"));
        Payment paymentData = new Payment();
        paymentData.setEntity(entity);
        Payload payload = new Payload();
        payload.setPayment(paymentData);
        PaymentPayLoad event = new PaymentPayLoad();
        event.setPayload(payload);
        event.setEvent("captured".equals(status) ? "payment.captured" : "payment.failed");
        emailMethodAndUpdate(event, status, payment.getRaz_order_id(), entity.getId());
    }
    @Transactional
    public void verify(String signature, String rawBody, PaymentPayLoad payload) {

        if (!validWebhookSignature(signature, rawBody))
            throw new BadRequestExceptionClass("Invalid Razorpay webhook signature");
        if (payload == null || payload.getPayload() == null || payload.getPayload().getPayment() == null
                || payload.getPayload().getPayment().getEntity() == null)
            throw new BadRequestExceptionClass("Webhook does not contain a payment entity");
        var webhookPayment = payload.getPayload().getPayment().getEntity();
        if (webhookPayment.getId() == null || webhookPayment.getOrder_id() == null || webhookPayment.getStatus() == null)
            throw new BadRequestExceptionClass("Webhook payment is missing its id, order id, or status");

        log.info("Payload {}",payload);
        String raz_status = payload.getPayload().getPayment().getEntity().getStatus();
        log.info("Status :{}",raz_status);
        String raz_orderId = payload.getPayload().getPayment().getEntity().getOrder_id();
        log.info("OrderId: {}",raz_orderId);
        String raz_paymentId= payload.getPayload().getPayment().getEntity().getId();
        log.info("PaymentId:{}",raz_paymentId);
        log.info("Signature {}",signature);

        emailMethodAndUpdate(payload, raz_status,raz_orderId,raz_paymentId);

    }

    private boolean validWebhookSignature(String signature, String rawBody) {
        if (webhookSecret == null || webhookSecret.isBlank() || signature == null || rawBody == null) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
            StringBuilder expected = new StringBuilder();
            for (byte value : digest) expected.append(String.format("%02x", value));
            return signature != null && MessageDigest.isEqual(
                    expected.toString().getBytes(StandardCharsets.US_ASCII),
                    signature.getBytes(StandardCharsets.US_ASCII));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not verify Razorpay webhook signature", exception);
        }
    }

    private void emailMethodAndUpdate(PaymentPayLoad payload, String raz_status, String raz_orderId, String raz_paymentId) {
        int update=999;
        PaymentStatusOrder result = paymentRepo.findOrderIdAndStatus(raz_orderId).orElseThrow();
        var paymentDetails = payload.getPayload().getPayment().getEntity();
        recordAttempt(result.getOrderId(), raz_orderId, raz_paymentId, paymentDetails.getMethod(), raz_status,
                paymentDetails.getError_code() == null ? null : paymentDetails.getError_code().toString(),
                paymentDetails.getError_description() == null ? null : paymentDetails.getError_description().toString());

        if(raz_status.equals("failed")){
            if (result.getStatus() == Status.SUCCESS) return;
            update = paymentRepo.setStatusAndPaymentId(Status.FAILED,LocalDateTime.now(), raz_paymentId,raz_orderId);
            publishPaymentFailureCompensation(result.getOrderId(), "PAYMENT_FAILED");
        }
        else if(raz_status.equals("captured") || "payment.captured".equals(payload.getEvent())
                || "order.paid".equals(payload.getEvent())){
            Long orderId =result.getOrderId();
            System.out.println(orderId);
            System.out.println(result.getStatus());
            if(result.getStatus()==Status.SUCCESS) {
                try {
                    orderClient.paymentSucceeded(orderId).getBody();
                } catch (FeignException.BadRequest | FeignException.Conflict exception) {
                    issueRefund(orderId, raz_orderId, raz_paymentId);
                }
                return;
            }
            if (result.getStatus() == Status.REFUNDED || result.getStatus() == Status.REFUND_PENDING) return;
            update=paymentRepo.setStatusAndPaymentId(Status.SUCCESS,LocalDateTime.now(),raz_paymentId,raz_orderId);
            try {
                orderClient.paymentSucceeded(orderId).getBody();
            } catch (FeignException.BadRequest | FeignException.Conflict exception) {
                issueRefund(orderId, raz_orderId, raz_paymentId);
                return;
            }
            //Email kafka
            //getDataFromCacheOfOrderPlace
            OrderPlace cacheOrder = cacheService.getOrderPlace(orderId);
            if (cacheOrder == null) {
                PaymentEntity payment = paymentRepo.findByOrderId(orderId).orElseThrow();
                cacheOrder = cacheService.putOrderPlace(orderId,
                        new UserDetailsDto(payment.getEmail(), payment.getUser_id()));
            }
            if (cacheOrder == null) throw new IllegalStateException("Could not load order details for confirmation email");
            List<ItemDto> list = cacheOrder.getItems().stream().toList();

            log.info("order get from cache:{}",cacheOrder);
            log.info("List of items:{}",list);
            OrderPaymentEmail emailSend=new OrderPaymentEmail(raz_orderId,raz_paymentId,cacheOrder);
            try {
                Set<ConstraintViolation<OrderPaymentEmail>> violations = validator.validate(emailSend);
                if (!violations.isEmpty()) {
                    throw new IllegalArgumentException(violations.stream()
                            .map(ConstraintViolation::getMessage)
                            .distinct()
                            .toList()
                            .toString());
                }
                template.send(topic, raz_orderId,emailSend);
                System.out.println("email send of orderPlace to "+emailSend.getOrder().getUserEmail());
            }
            catch (Exception e){
                System.out.println("email not send for order place with email :"+emailSend.getOrder().getUserEmail());
            }
            cacheService.remove(orderId);
        }
        log.info("Payment Status updated with "+update+" and Status is "+raz_status);
    }

    private void recordAttempt(Long orderId, String razorpayOrderId, String paymentId, String method,
                               String status, String errorCode, String errorDescription) {
        PaymentAttemptEntity attempt = paymentAttemptRepo.findByRazorpayPaymentId(paymentId)
                .orElseGet(PaymentAttemptEntity::new);
        if (attempt.getStatus() != null && ("CAPTURED".equals(attempt.getStatus())
                || "SUCCESS".equals(attempt.getStatus())) && !"captured".equalsIgnoreCase(status)) return;
        attempt.setOrderId(orderId);
        attempt.setRazorpayOrderId(razorpayOrderId);
        attempt.setRazorpayPaymentId(paymentId);
        attempt.setMethod(method);
        attempt.setStatus(status.toUpperCase(Locale.ROOT));
        attempt.setErrorCode(errorCode);
        attempt.setErrorDescription(errorDescription);
        attempt.setUpdatedAt(LocalDateTime.now());
        paymentAttemptRepo.save(attempt);
    }

    private void issueRefund(Long orderId, String razorpayOrderId, String paymentId) {
        PaymentEntity payment = paymentRepo.findByOrderId(orderId).orElseThrow();
        try {
            JSONObject request = new JSONObject();
            request.put("amount", Math.round(payment.getAmount() * 100));
            request.put("speed", "normal");
            request.put("receipt", "refund_order_" + orderId);
            com.razorpay.Refund refund = razorpayClient.payments.refund(paymentId, request);
            String refundStatus = refund.get("status");
            payment.setStatus("processed".equalsIgnoreCase(refundStatus) ? Status.REFUNDED : Status.REFUND_PENDING);
            payment.setRaz_payment_id(paymentId);
            payment.setRazorpayRefundId(refund.get("id"));
            payment.setUpdatedAt(LocalDateTime.now());
            paymentRepo.save(payment);
        } catch (RazorpayException exception) {
            payment.setStatus(Status.REFUND_REQUIRED);
            payment.setUpdatedAt(LocalDateTime.now());
            paymentRepo.save(payment);
            log.error("Refund could not be initiated for captured payment {}; manual retry is required", paymentId, exception);
        }
        paymentAttemptRepo.findByRazorpayPaymentId(paymentId).ifPresent(attempt -> {
            attempt.setStatus(payment.getStatus().name());
            attempt.setUpdatedAt(LocalDateTime.now());
            paymentAttemptRepo.save(attempt);
        });
        if (payment.getStatus() == Status.REFUNDED || payment.getStatus() == Status.REFUND_PENDING)
            log.warn("Captured payment {} could not be matched to available inventory and was refunded", paymentId);
        publishPaymentFailureCompensation(orderId, "PAYMENT_REFUNDED_AFTER_ORDER_COMMIT_FAILURE");
    }

    private void publishPaymentFailureCompensation(Long orderId, String reason) {
        try {
            template.send(paymentCompensationTopic, String.valueOf(orderId),
                    new PaymentFailureCompensation(orderId, reason)).get();
        } catch (Exception publishFailure) {
            log.error("Could not publish payment compensation for order {}; payment reconciliation will retry",
                    orderId, publishFailure);
            throw new IllegalStateException("Could not publish payment compensation for order " + orderId,
                    publishFailure);
        }
    }
}
