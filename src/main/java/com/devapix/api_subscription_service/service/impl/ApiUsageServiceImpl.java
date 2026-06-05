package com.devapix.api_subscription_service.service.impl;

import com.devapix.api_subscription_service.client.ApiCatalogClient;
import com.devapix.api_subscription_service.dto.RecordUsageRequest;
import com.devapix.api_subscription_service.dto.response.ApiUsageResponse;
import com.devapix.api_subscription_service.dto.response.PlanResponse;
import com.devapix.api_subscription_service.dto.response.UsageStatsResponse;
import com.devapix.api_subscription_service.exception.ResourceNotFoundException;
import com.devapix.api_subscription_service.exception.SubscriptionLimitExceededException;
import com.devapix.api_subscription_service.mapper.SubscriptionMapper;
import com.devapix.api_subscription_service.model.ApiSubscription;
import com.devapix.api_subscription_service.model.ApiUsage;
import com.devapix.api_subscription_service.repo.ApiSubscriptionRepo;
import com.devapix.api_subscription_service.repo.ApiUsageRepo;
import com.devapix.api_subscription_service.service.ApiUsageService;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ApiUsageServiceImpl implements ApiUsageService{
    private final ApiUsageRepo usageRepo;
    private final ApiSubscriptionRepo subscriptionRepo;
    private final ApiCatalogClient apiCatalogClient;
    private final com.devapix.api_subscription_service.client.AuthClient authClient;
    private final MessageSource messageSource;

    @Transactional
    public ApiUsageResponse recordUsage(RecordUsageRequest request) {
        log.info("Recording usage for apiKey: {} endpoint: {} status: {}", request.getApiKey(), request.getEndpoint(), request.getStatusCode());

        ApiSubscription subscription = subscriptionRepo.findByApiKey(request.getApiKey()).orElseThrow(() ->
                new ResourceNotFoundException(messageSource.getMessage("error.subscription.not.found", new Object[]{request.getApiKey()}, Locale.ENGLISH)));

        log.info("Found subscription: id={}, consumerId={}, apiId={}, status={}, startDate={}", 
            subscription.getId(), subscription.getConsumerId(), subscription.getApiId(), subscription.getStatus(), subscription.getStartDate());

        if (!"ACTIVE".equals(subscription.getStatus())) {
            throw new IllegalArgumentException(messageSource.getMessage("error.api.key.inactive", new Object[]{subscription.getStatus()}, Locale.ENGLISH));
        }

        PlanResponse plan = apiCatalogClient.getPlanById(subscription.getPlanId());
        int requestLimit = plan.getRequestLimit();
        log.info("Plan limit: {} requests", requestLimit);

        if (requestLimit > 0 && requestLimit != -1) {
            LocalDateTime from = subscription.getStartDate().atStartOfDay();
            long usedCount = usageRepo.countByApiKeyAfter(subscription.getApiKey(), from);
            log.info("Consumer {} used {} / {} requests for API {} (since {})", subscription.getConsumerId(), usedCount, requestLimit, subscription.getApiId(), from);

            if (usedCount >= requestLimit) {
                log.warn("Request limit exceeded for consumer {} on API {}", subscription.getConsumerId(), subscription.getApiId());
                throw new SubscriptionLimitExceededException(messageSource.getMessage("error.request.limit.exceeded", new Object[]{requestLimit}, Locale.ENGLISH));
            }
        }

        ApiUsage usage = ApiUsage.builder().apiId(subscription.getApiId()).consumerId(subscription.getConsumerId()).apiKey(request.getApiKey()).endpoint(request.getEndpoint()).requestTime(LocalDateTime.now()).statusCode(request.getStatusCode()).responseTimeMs(request.getResponseTimeMs()).httpMethod(request.getHttpMethod()).ipAddress(request.getIpAddress()).build();

        ApiUsage saved = usageRepo.save(usage);
        log.info("Usage SAVED: id={} apiKey={} apiId={} consumer={} statusCode={}", saved.getId(), saved.getApiKey(), saved.getApiId(), saved.getConsumerId(), saved.getStatusCode());
        return SubscriptionMapper.toUsageDTO(saved);
    }

    public Page<ApiUsageResponse> getMyUsage(Integer consumerId, int page, int size) {
        log.debug("Fetching usage history for consumer {}, page={}, size={}", consumerId, page, size);
        Pageable pageable = PageRequest.of(page, size, Sort.by("requestTime").descending());
        return usageRepo.findByConsumerId(consumerId, pageable).map(SubscriptionMapper::toUsageDTO);
    }

    public Page<ApiUsageResponse> getUsageByApiKey(String apiKey, int page, int size) {
        log.debug("Fetching usage for apiKey: {}", apiKey);
        Pageable pageable = PageRequest.of(page, size, Sort.by("requestTime").descending());
        return usageRepo.findByApiKey(apiKey, pageable).map(SubscriptionMapper::toUsageDTO);
    }

    public Page<ApiUsageResponse> getUsageByApiId(Integer apiId, int page, int size) {
        log.debug("Fetching usage for apiId: {}", apiId);
        Pageable pageable = PageRequest.of(page, size, Sort.by("requestTime").descending());
        Page<ApiUsageResponse> usages = usageRepo.findByApiId(apiId, pageable).map(SubscriptionMapper::toUsageDTO);
        
        List<Integer> consumerIds = usages.getContent().stream().map(ApiUsageResponse::getConsumerId).distinct().toList();
        if (!consumerIds.isEmpty()) {
            try {
                var users = authClient.getUsersBatch(consumerIds);
                usages.forEach(u -> {
                    var user = users.get(u.getConsumerId());
                    if (user != null) {
                        u.setConsumerName(user.getName());
                        u.setConsumerEmail(user.getEmail());
                    }
                });
            } catch (Exception e) {
                log.warn("Failed to fetch user info for usage logs: {}", e.getMessage());
            }
        }
        return usages;
    }

    public UsageStatsResponse getStats(String apiKey) {
        log.debug("Computing usage stats for apiKey: {}", apiKey);
        ApiSubscription subscription = subscriptionRepo.findByApiKey(apiKey).orElseThrow(() -> new ResourceNotFoundException(messageSource.getMessage("error.subscription.key.not.found", new Object[]{apiKey}, Locale.ENGLISH)));
        long total     = usageRepo.countByApiKeyAfter(apiKey, LocalDateTime.of(2000, 1, 1, 0, 0));
        long last24h   = usageRepo.countByApiKeyAfter(apiKey, LocalDateTime.now().minusHours(24));
        long last7d    = usageRepo.countByApiKeyAfter(apiKey, LocalDateTime.now().minusDays(7));
        long last30d   = usageRepo.countByApiKeyAfter(apiKey, LocalDateTime.now().minusDays(30));
        List<Object[]> rows = usageRepo.countByStatusCodeForKey(apiKey);
        Map<Integer, Long> statusBreakdown = new HashMap<>();
        for (Object[] row : rows) {
            statusBreakdown.put((Integer) row[0], (Long) row[1]);
        }

        PlanResponse plan = apiCatalogClient.getPlanById(subscription.getPlanId());
        int requestLimit = plan.getRequestLimit();
        long remaining = requestLimit > 0 && requestLimit != -1 ? Math.max(0, requestLimit - last30d) : -1;

        return UsageStatsResponse.builder().apiKey(apiKey).apiId(subscription.getApiId()).consumerId(subscription.getConsumerId()).totalRequests(total).requestsLast24Hours(last24h).requestsLast7Days(last7d).requestsLast30Days(last30d).statusCodeBreakdown(statusBreakdown).requestLimit(requestLimit).remainingRequests(remaining).build();
    }
}
