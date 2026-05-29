package com.devapix.api_subscription_service.service.impl;

import com.devapix.api_subscription_service.service.ApiUsageService;
import com.devapix.api_subscription_service.client.ApiCatalogClient;

import com.devapix.api_subscription_service.dto.response.ApiUsageResponse;
import com.devapix.api_subscription_service.dto.RecordUsageRequest;
import com.devapix.api_subscription_service.dto.response.UsageStatsResponse;
import com.devapix.api_subscription_service.exception.ResourceNotFoundException;
import com.devapix.api_subscription_service.exception.SubscriptionLimitExceededException;
import com.devapix.api_subscription_service.mapper.SubscriptionMapper;
import com.devapix.api_subscription_service.model.ApiSubscription;
import com.devapix.api_subscription_service.model.ApiUsage;
import com.devapix.api_subscription_service.repo.ApiSubscriptionRepo;
import com.devapix.api_subscription_service.repo.ApiUsageRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ApiUsageServiceImpl implements ApiUsageService{
    private final ApiUsageRepo usageRepo;
    private final ApiSubscriptionRepo subscriptionRepo;
    private final ApiCatalogClient apiCatalogClient;
    private final MessageSource messageSource;


    @Transactional
    public ApiUsageResponse recordUsage(RecordUsageRequest request) {
        log.debug("Recording usage for apiKey: {} endpoint: {}", request.getApiKey(), request.getEndpoint());

        ApiSubscription subscription = subscriptionRepo.findByApiKey(request.getApiKey()).orElseThrow(() ->
                new ResourceNotFoundException(messageSource.getMessage("error.subscription.not.found", new Object[]{request.getApiKey()}, Locale.ENGLISH)));

        if (!"ACTIVE".equals(subscription.getStatus())) {
            throw new IllegalArgumentException(messageSource.getMessage("error.api.key.inactive", new Object[]{subscription.getStatus()}, Locale.ENGLISH));
        }

        var api = apiCatalogClient.getApiById(subscription.getApiId());
        int requestLimit = api.getRequestLimit();

        if (requestLimit > 0) {

            LocalDateTime from = subscription.getStartDate().atStartOfDay();
            long usedCount = usageRepo.countUsageByConsumerAndApi(subscription.getConsumerId(), subscription.getApiId(), from);

            log.debug("Consumer {} used {} / {} requests for API {}", subscription.getConsumerId(), usedCount, requestLimit, subscription.getApiId());

            if (usedCount >= requestLimit) {
                log.warn("Request limit exceeded for consumer {} on API {}", subscription.getConsumerId(), subscription.getApiId());
                throw new SubscriptionLimitExceededException(messageSource.getMessage("error.request.limit.exceeded", new Object[]{requestLimit}, Locale.ENGLISH));
            }
        }

        ApiUsage usage = ApiUsage.builder().apiId(subscription.getApiId()).consumerId(subscription.getConsumerId()).apiKey(request.getApiKey())
                .endpoint(request.getEndpoint()).requestTime(LocalDateTime.now()).statusCode(request.getStatusCode()).responseTimeMs(request.getResponseTimeMs())
                .httpMethod(request.getHttpMethod()).ipAddress(request.getIpAddress()).build();

        ApiUsage saved = usageRepo.save(usage);
        log.info("Usage recorded: id={} apiId={} consumer={} statusCode={}", saved.getId(), saved.getApiId(), saved.getConsumerId(), saved.getStatusCode());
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
        return usageRepo.findByApiId(apiId, pageable).map(SubscriptionMapper::toUsageDTO);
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

        var api = apiCatalogClient.getApiById(subscription.getApiId());
        int requestLimit = api.getRequestLimit();
        long remaining = requestLimit > 0 ? Math.max(0, requestLimit - last30d) : -1;

        return UsageStatsResponse.builder().apiKey(apiKey).apiId(subscription.getApiId()).consumerId(subscription.getConsumerId())
                .totalRequests(total).requestsLast24Hours(last24h).requestsLast7Days(last7d).requestsLast30Days(last30d).statusCodeBreakdown(statusBreakdown)
                .requestLimit(requestLimit).remainingRequests(remaining).build();
    }
}
