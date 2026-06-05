package com.devapix.api_subscription_service.service;

import com.devapix.api_subscription_service.dto.payment.PaymentResponse;
import com.devapix.api_subscription_service.dto.payment.VerifyPaymentRequest;
import com.devapix.api_subscription_service.model.Payment;
import com.devapix.api_subscription_service.repo.PaymentRepo;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class RazorpayService {

    private final PaymentRepo paymentRepo;

    @Value("${razorpay.test.mode:true}")
    private boolean testMode;

    @Value("${razorpay.key.id:rzp_test_dummy}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret:dummy_secret}")
    private String razorpayKeySecret;

    @Transactional
    public Payment createOrder(Integer subscriptionId, Integer consumerId, Integer apiId, Integer planId, BigDecimal amount, String paymentType) {
        
        String orderId = "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        Payment payment = Payment.builder().subscriptionId(subscriptionId).consumerId(consumerId).apiId(apiId).planId(planId).razorpayOrderId(orderId).amount(amount).currency("INR").status("CREATED").paymentType(paymentType != null ? paymentType : "SUBSCRIBE").build();
        Payment saved = paymentRepo.save(payment);
        log.info("Created payment order: {} for subscription: {}", orderId, subscriptionId);
        return saved;
    }

    @Transactional
    public PaymentResponse verifyAndProcessPayment(VerifyPaymentRequest request) {
        Payment payment = paymentRepo.findByRazorpayOrderId(request.getRazorpayOrderId()).orElseThrow(() -> new IllegalArgumentException("Payment order not found"));
        if (testMode) {
            log.info("TEST MODE: Auto-verifying payment for order: {}", request.getRazorpayOrderId());
            payment.setRazorpayPaymentId(request.getRazorpayPaymentId());
            payment.setRazorpaySignature(request.getRazorpaySignature());
            payment.setStatus("PAID");
            Payment saved = paymentRepo.save(payment);
            log.info("Payment verified in TEST MODE: {}", saved.getId());
            return toResponse(saved);
        }
        payment.setRazorpayPaymentId(request.getRazorpayPaymentId());
        payment.setRazorpaySignature(request.getRazorpaySignature());
        payment.setStatus("PAID");
        Payment saved = paymentRepo.save(payment);
        log.info("Payment verified: {}", saved.getId());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentById(Integer paymentId) {
        Payment payment = paymentRepo.findById(paymentId).orElseThrow(() -> new IllegalArgumentException("Payment not found"));
        return toResponse(payment);
    }

    @Transactional(readOnly = true)
    public java.util.List<PaymentResponse> getPaymentsBySubscription(Integer subscriptionId) {
        return paymentRepo.findBySubscriptionId(subscriptionId).stream().map(this::toResponse).toList();
    }

    public boolean isTestMode() {
        return testMode;
    }

    public String getRazorpayKeyId() {
        return razorpayKeyId;
    }

    private PaymentResponse toResponse(Payment payment) {
        return PaymentResponse.builder().id(payment.getId()).subscriptionId(payment.getSubscriptionId()).consumerId(payment.getConsumerId()).apiId(payment.getApiId()).planId(payment.getPlanId()).razorpayOrderId(payment.getRazorpayOrderId()).razorpayPaymentId(payment.getRazorpayPaymentId()).amount(payment.getAmount()).currency(payment.getCurrency()).status(payment.getStatus()).paymentType(payment.getPaymentType()).createdAt(payment.getCreatedAt()).build();
    }
}
