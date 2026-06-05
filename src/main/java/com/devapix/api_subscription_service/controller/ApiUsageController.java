package com.devapix.api_subscription_service.controller;

import com.devapix.api_subscription_service.dto.RecordUsageRequest;
import com.devapix.api_subscription_service.dto.response.ApiKeyValidationResponse;
import com.devapix.api_subscription_service.dto.response.ApiUsageResponse;
import com.devapix.api_subscription_service.dto.response.UsageStatsResponse;
import com.devapix.api_subscription_service.service.ApiUsageService;
import com.devapix.api_subscription_service.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Slf4j
@Tag(name = "API Usage", description = "Record and query API usage logs")
public class ApiUsageController {

    private final ApiUsageService usageService;
    private  final SubscriptionService  subscriptionService;

    @PostMapping("/internal/usage")
    @Operation(summary = "[Internal] Record API usage", description = "Called by the API gateway to log each request. Validates API key and enforces rate limits.")
    public ResponseEntity<?> recordUsage(@Valid @RequestBody RecordUsageRequest request) {
        log.info("POST /internal/usage - apiKey: {} endpoint: {} status: {}", request.getApiKey(), request.getEndpoint(), request.getStatusCode());
        try {
            ApiUsageResponse response = usageService.recordUsage(request);
            log.info("Usage recorded successfully: id={}", response.getId());
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (Exception e) {
            log.error("Failed to record usage: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/internal/usage/validate")
    public ResponseEntity<ApiKeyValidationResponse> validateKey(@RequestParam String apiKey) {
        var sub = subscriptionService.getApiKeyStatus(apiKey);
        return ResponseEntity.ok(new ApiKeyValidationResponse(sub.getStatus(), sub.getConsumerId(), sub.getApiId()));
    }

    @GetMapping("/internal/subscriptions/active")
    @Operation(summary = "[Internal] Check active subscription", description = "Checks if an active subscription exists for a consumer and an API.")
    public ResponseEntity<Boolean> hasActiveSubscription(
            @RequestParam Integer consumerId,
            @RequestParam Integer apiId) {
        log.info("GET /internal/subscriptions/active - consumerId: {}, apiId: {}", consumerId, apiId);
        return ResponseEntity.ok(subscriptionService.hasActiveSubscription(consumerId, apiId));
    }

    @GetMapping("/usage")
    @Operation(summary = "Get my usage history", description = "Returns paginated usage logs for the authenticated consumer across all API keys.")
    public ResponseEntity<Page<ApiUsageResponse>> getMyUsage(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size, @Parameter(hidden = true) @RequestHeader("X-User-Id") String userIdStr) {
        Integer consumerId = Integer.parseInt(userIdStr);
        log.info("GET /usage - consumer: {}, page: {}, size: {}", consumerId, page, size);
        return ResponseEntity.ok(usageService.getMyUsage(consumerId, page, size));
    }

    @GetMapping("/usage/key/{apiKey}")
    @Operation(summary = "Get usage by API key", description = "Returns paginated usage logs for a specific API key.")
    public ResponseEntity<Page<ApiUsageResponse>> getUsageByApiKey(@PathVariable String apiKey, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        log.info("GET /usage/key/{} - page: {}", apiKey, page);
        return ResponseEntity.ok(usageService.getUsageByApiKey(apiKey, page, size));
    }

    @GetMapping("/usage/stats/{apiKey}")
    @Operation(summary = "Get usage stats for an API key", description = "Returns aggregated statistics including total requests, rolling window counts, and status code breakdown.")
    public ResponseEntity<UsageStatsResponse> getStats(@PathVariable String apiKey) {
        log.info("GET /usage/stats/{}", apiKey);
        return ResponseEntity.ok(usageService.getStats(apiKey));
    }

    @GetMapping("/usage/api/{apiId}")
    @Operation(summary = "Get usage by API ID", description = "Returns paginated usage logs for an API. Intended for API owners.")
    public ResponseEntity<Page<ApiUsageResponse>> getUsageByApiId(@PathVariable Integer apiId, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        log.info("GET /usage/api/{} - page: {}", apiId, page);
        return ResponseEntity.ok(usageService.getUsageByApiId(apiId, page, size));
    }
}
