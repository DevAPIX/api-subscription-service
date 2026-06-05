package com.devapix.api_subscription_service.controller;


import com.devapix.api_subscription_service.client.ApiCatalogClient;
import com.devapix.api_subscription_service.dto.SubscribeRequest;
import com.devapix.api_subscription_service.dto.payment.CreatePaymentRequest;
import com.devapix.api_subscription_service.dto.payment.PaymentResponse;
import com.devapix.api_subscription_service.dto.payment.VerifyPaymentRequest;
import com.devapix.api_subscription_service.dto.response.ApiCatalogResponse;
import com.devapix.api_subscription_service.dto.response.PlanResponse;
import com.devapix.api_subscription_service.dto.response.SubscriberResponse;
import com.devapix.api_subscription_service.dto.response.SubscriptionResponse;
import com.devapix.api_subscription_service.model.Payment;
import com.devapix.api_subscription_service.repo.PaymentRepo;
import com.devapix.api_subscription_service.service.RazorpayService;
import com.devapix.api_subscription_service.service.SubscriptionService;
import com.devapix.api_subscription_service.service.impl.SubscriptionServiceImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/subscriptions")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Subscriptions", description = "Manage API subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final SubscriptionServiceImpl subscriptionServiceImpl;
    private final RazorpayService razorpayService;
    private final ApiCatalogClient apiCatalogClient;
    private final PaymentRepo paymentRepo;

    @PostMapping("/renew/{id}")
    @Operation(summary = "Renew a subscription", description = "Renew an expired or quota-exhausted subscription with a new plan.")
    public ResponseEntity<SubscriptionResponse> renewSubscription(@PathVariable Integer id, @RequestParam Integer newPlanId, @Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        Integer consumerId = Integer.parseInt(userIdStr);
        log.info("POST /subscriptions/renew/{} - consumer: {}, newPlanId: {}", id, consumerId, newPlanId);
        SubscriptionResponse response = subscriptionService.renewSubscription(consumerId, id, newPlanId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/payments/create")
    @Operation(summary = "Create a payment order", description = "Create a Razorpay payment order for subscription/renewal.")
    public ResponseEntity<Map<String, Object>> createPaymentOrder(@Valid @RequestBody CreatePaymentRequest request, @Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        Integer consumerId = Integer.parseInt(userIdStr);
        log.info("POST /subscriptions/payments/create - consumer: {}, subscription: {}", consumerId, request.getSubscriptionId());

        SubscriptionResponse subscription = subscriptionService.getSubscriptionById(consumerId, request.getSubscriptionId());

        java.math.BigDecimal amount = java.math.BigDecimal.ZERO;
        try {
            PlanResponse plan = apiCatalogClient.getPlanById(request.getPlanId());
            amount = plan.getPrice() != null && plan.getPrice().compareTo(java.math.BigDecimal.ZERO) > 0
                    ? plan.getPrice()
                    : java.math.BigDecimal.ZERO;
            log.info("Plan {} price: {}", request.getPlanId(), amount);
        } catch (Exception e) {
            log.warn("Could not fetch plan price for planId: {}, using default", request.getPlanId());
        }

        Payment payment = razorpayService.createOrder(request.getSubscriptionId(), consumerId, request.getApiId(), request.getPlanId(), amount, request.getPaymentType());

        Map<String, Object> response = Map.of("orderId", payment.getRazorpayOrderId(), "amount", payment.getAmount(), "currency", payment.getCurrency(),
                "keyId", razorpayService.getRazorpayKeyId(), "testMode", razorpayService.isTestMode(), "paymentId", payment.getId());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/payments/verify")
    @Operation(summary = "Verify payment", description = "Verify Razorpay payment and complete the transaction.")
    public ResponseEntity<PaymentResponse> verifyPayment(
            @Valid @RequestBody VerifyPaymentRequest request) {
        log.info("POST /subscriptions/payments/verify - order: {}", request.getRazorpayOrderId());
        PaymentResponse response = razorpayService.verifyAndProcessPayment(request);
        
        if ("PAID".equals(response.getStatus())) {
            try {
                com.devapix.api_subscription_service.model.ApiSubscription sub = subscriptionService.getSubscriptionEntityById(response.getSubscriptionId());
                if ("PENDING_PAYMENT".equals(sub.getStatus())) {
                    subscriptionService.activateSubscription(sub.getId());
                }
            } catch (Exception e) {
                log.error("Failed to activate subscription {} after payment", response.getSubscriptionId(), e);
            }
        }
        
        return ResponseEntity.ok(response);
    }

    @GetMapping("/payments/{paymentId}")
    @Operation(summary = "Get payment details")
    public ResponseEntity<PaymentResponse> getPayment(@PathVariable Integer paymentId, @Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        log.info("GET /subscriptions/payments/{} - consumer: {}", paymentId, userIdStr);
        PaymentResponse response = razorpayService.getPaymentById(paymentId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/payments/me")
    @Operation(summary = "Get my transaction history", description = "Returns all payments/transactions for the authenticated consumer.")
    public ResponseEntity<List<PaymentResponse>> getMyTransactions(@Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        Integer consumerId = Integer.parseInt(userIdStr);
        log.info("GET /subscriptions/payments/me - consumer: {}", consumerId);
        List<Payment> payments = paymentRepo.findByConsumerIdOrderByCreatedAtDesc(consumerId);
        List<PaymentResponse> response = payments.stream().map(p -> PaymentResponse.builder().id(p.getId()).subscriptionId(p.getSubscriptionId()).consumerId(p.getConsumerId()).apiId(p.getApiId()).planId(p.getPlanId()).razorpayOrderId(p.getRazorpayOrderId()).razorpayPaymentId(p.getRazorpayPaymentId()).amount(p.getAmount()).currency(p.getCurrency()).status(p.getStatus()).paymentType(p.getPaymentType()).createdAt(p.getCreatedAt()).build()
        ).collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }

    @PostMapping
    @Operation(summary = "Subscribe to an API", description = "Subscribe the authenticated consumer to an API. Generates a unique API key.")
    public ResponseEntity<SubscriptionResponse> subscribe(@Valid @RequestBody SubscribeRequest request, @Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        Integer consumerId = Integer.parseInt(userIdStr);
        log.info("POST /subscriptions - consumer: {}, apiId: {}", consumerId, request.getApiId());
        SubscriptionResponse response = subscriptionService.subscribe(consumerId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "Get my subscriptions", description = "Returns all subscriptions (active, expired, cancelled) for the authenticated consumer.")
    public ResponseEntity<List<SubscriptionResponse>> getMySubscriptions(@Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        Integer consumerId = Integer.parseInt(userIdStr);
        log.info("GET /subscriptions - consumer: {}", consumerId);
        return ResponseEntity.ok(subscriptionService.getMySubscriptions(consumerId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a subscription by ID")
    public ResponseEntity<SubscriptionResponse> getSubscriptionById(@PathVariable Integer id, @Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        Integer consumerId = Integer.parseInt(userIdStr);
        log.info("GET /subscriptions/{} - consumer: {}", id, consumerId);
        return ResponseEntity.ok(subscriptionService.getSubscriptionById(consumerId, id));
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Cancel a subscription", description = "Cancels an active subscription.")
    public ResponseEntity<SubscriptionResponse> cancelSubscription(@PathVariable Integer id, @Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        Integer consumerId = Integer.parseInt(userIdStr);
        log.info("PATCH /subscriptions/{}/cancel - consumer: {}", id, consumerId);
        SubscriptionResponse response = subscriptionService.cancel(consumerId, id);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/regenerate-key")
    @Operation(summary = "Regenerate API Key", description = "Generates a new API key and invalidates the old one immediately.")
    public ResponseEntity<SubscriptionResponse> regenerateApiKey(@PathVariable Integer id, @Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        Integer consumerId = Integer.parseInt(userIdStr);
        log.info("POST /subscriptions/{}/regenerate-key - consumer: {}", id, consumerId);
        SubscriptionResponse response = subscriptionService.regenerateApiKey(consumerId, id);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/internal/{apiKey}/limits")
    public ResponseEntity<SubscriptionResponse> getSubscriptionLimits(@PathVariable String apiKey) {
        log.info("GET /internal/subscriptions/{}/limits", apiKey);
        SubscriptionResponse response = subscriptionService.validateApiKey(apiKey);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/internal/api/{apiId}")
    @Operation(summary = "[Internal] Revoke subscriptions for a deleted API")
    public ResponseEntity<Void> revokeSubscriptionsForApi(@PathVariable Integer apiId) {
        log.info("DELETE /subscriptions/internal/api/{} - revoking all subscriptions", apiId);
        subscriptionService.revokeSubscriptionsByApi(apiId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/internal/api/{apiId}/has-active")
    @Operation(summary = "[Internal] Check if an API has active subscriptions")
    public ResponseEntity<Boolean> hasActiveSubscriptionsForApi(@PathVariable Integer apiId) {
        log.info("GET /subscriptions/internal/api/{}/has-active", apiId);
        boolean hasActive = subscriptionService.hasActiveSubscriptionsForApi(apiId);
        return ResponseEntity.ok(hasActive);
    }

    @GetMapping("/api/{apiId}/subscribers")
    @Operation(summary = "Get subscribers for an API", description = "Returns all subscribers for an API. Only the API owner can access this.")
    public ResponseEntity<List<SubscriberResponse>> getSubscribersForApi(@PathVariable Integer apiId, @Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        Integer userId = Integer.parseInt(userIdStr);
        log.info("GET /subscriptions/api/{}/subscribers - user: {}", apiId, userId);
        try {
            ApiCatalogResponse api = apiCatalogClient.getApiById(apiId);
            if (api == null || !api.getOwnerId().equals(userId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
        } catch (Exception e) {
            log.error("Failed to verify API ownership for apiId {}: {}", apiId, e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        List<SubscriberResponse> subscribers = subscriptionServiceImpl.getSubscribersByApi(apiId);
        return ResponseEntity.ok(subscribers);
    }
}
