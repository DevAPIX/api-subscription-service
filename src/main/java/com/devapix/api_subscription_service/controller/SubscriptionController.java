package com.devapix.api_subscription_service.controller;

import com.devapix.api_subscription_service.dto.SubscribeRequest;
import com.devapix.api_subscription_service.dto.response.SubscriptionResponse;
import com.devapix.api_subscription_service.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/subscriptions")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Subscriptions", description = "Manage API subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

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
    @Operation(summary = "Cancel a subscription", description = "Cancels an active subscription. The API key is invalidated immediately.")
    public ResponseEntity<SubscriptionResponse> cancelSubscription(@PathVariable Integer id, @Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        Integer consumerId = Integer.parseInt(userIdStr);
        log.info("PATCH /subscriptions/{}/cancel - consumer: {}", id, consumerId);
        SubscriptionResponse response = subscriptionService.cancel(consumerId, id);
        return ResponseEntity.ok(response);
    }
}
