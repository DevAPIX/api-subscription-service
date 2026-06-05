package com.devapix.api_subscription_service.service.impl;

import com.devapix.api_subscription_service.client.ApiCatalogClient;
import com.devapix.api_subscription_service.client.AuthClient;
import com.devapix.api_subscription_service.client.UserInfoResponse;
import com.devapix.api_subscription_service.dto.SubscribeRequest;
import com.devapix.api_subscription_service.dto.response.ApiCatalogResponse;
import com.devapix.api_subscription_service.dto.response.PlanResponse;
import com.devapix.api_subscription_service.dto.response.SubscriberResponse;
import com.devapix.api_subscription_service.dto.response.SubscriptionResponse;
import com.devapix.api_subscription_service.exception.DuplicateSubscriptionException;
import com.devapix.api_subscription_service.exception.ResourceNotFoundException;
import com.devapix.api_subscription_service.mapper.SubscriptionMapper;
import com.devapix.api_subscription_service.model.ApiSubscription;
import com.devapix.api_subscription_service.repo.ApiSubscriptionRepo;
import com.devapix.api_subscription_service.repo.ApiUsageRepo;
import com.devapix.api_subscription_service.service.SubscriptionService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionServiceImpl implements SubscriptionService {
    private final ApiSubscriptionRepo subscriptionRepo;
    private final ApiUsageRepo apiUsageRepo;
    private final ApiCatalogClient apiCatalogClient;
    private final AuthClient authClient;
    private final MessageSource messageSource;

    @Transactional
    public SubscriptionResponse subscribe(Integer consumerId, SubscribeRequest request) {
        log.info("Consumer {} subscribing to API {} with plan {}", consumerId, request.getApiId(), request.getPlanId());

        ApiCatalogResponse api;
        try {
            api = apiCatalogClient.getApiById(request.getApiId());
        } catch (Exception e) {
            log.error("Failed to fetch API {} from catalog", request.getApiId(), e);
            throw new ResourceNotFoundException(messageSource.getMessage("error.api.not.found.catalog", new Object[]{request.getApiId()}, Locale.ENGLISH));
        }
        log.debug("API {} fetched from catalog: name={}", api.getId(), api.getName());

        if (api.getOwnerId() != null && api.getOwnerId().equals(consumerId)) {
            log.warn("Consumer {} attempted to subscribe to their own API {}", consumerId, request.getApiId());
            throw new IllegalArgumentException(messageSource.getMessage("error.owner.cannot.subscribe", null, Locale.ENGLISH));
        }

        if ("DEPRECATED".equals(api.getStatus()) || "DELETED".equals(api.getStatus())) {
            throw new IllegalArgumentException("Cannot subscribe to a " + api.getStatus().toLowerCase() + " API");
        }

        PlanResponse plan;
        try {
            plan = apiCatalogClient.getPlanById(request.getPlanId());
        } catch (Exception e) {
            log.error("Failed to fetch plan {} from catalog", request.getPlanId(), e);
            throw new ResourceNotFoundException(messageSource.getMessage("plan.not.found", new Object[]{request.getPlanId()}, Locale.ENGLISH));
        }
        log.debug("Plan {} fetched: name={}, price={}, requestLimit={}", 
                plan.getId(), plan.getName(), plan.getPrice(), plan.getRequestLimit());

        if (!plan.getApiId().equals(request.getApiId())) {
            throw new IllegalArgumentException(messageSource.getMessage("error.plan.not.for.api", null, Locale.ENGLISH));
        }

        if (!plan.getIsActive()) {
            throw new IllegalArgumentException(messageSource.getMessage("error.plan.inactive", null, Locale.ENGLISH));
        }

        if (plan.getIsCustomPricing()) {
            throw new IllegalArgumentException(messageSource.getMessage("error.custom.pricing.not.supported", null, Locale.ENGLISH));
        }

        boolean isFree = plan.getName().toLowerCase().contains("free") || (plan.getPrice() != null && plan.getPrice().compareTo(java.math.BigDecimal.ZERO) == 0);

        java.util.Optional<ApiSubscription> existing = subscriptionRepo.findByApiIdAndConsumerId(request.getApiId(), consumerId);

        if (isFree) {
            
            if (existing.isPresent() && existing.get().isHasUsedFreePlan()) {
                throw new DuplicateSubscriptionException("You have already used the Free plan for this API and cannot subscribe to it again.");
            }
        }

        LocalDate startDate = LocalDate.now();
        LocalDate endDate = computeEndDate(plan.getDurationDays(), startDate);
        String apiKey = generateApiKey(consumerId, request.getApiId());

        String initialStatus = isFree ? "ACTIVE" : "PENDING_PAYMENT";

        if (existing.isPresent()) {
            ApiSubscription sub = existing.get();
            if ("ACTIVE".equals(sub.getStatus())) {
                log.warn("Consumer {} already has an ACTIVE subscription to API {}", consumerId, request.getApiId());
                throw new DuplicateSubscriptionException(messageSource.getMessage("error.duplicate.subscription", null, Locale.ENGLISH));
            }
            
            log.info("Recycling existing subscription id={} (status={}) for consumer {} on API {}", sub.getId(), sub.getStatus(), consumerId, request.getApiId());
            sub.setPlanId(request.getPlanId());
            sub.setSubscriptionType(plan.getName());
            sub.setStatus(initialStatus);
            sub.setApiKey(apiKey);
            sub.setStartDate(startDate);
            sub.setEndDate(endDate);
            sub.setCancelAtPeriodEnd(false);
            if (isFree) {
                sub.setHasUsedFreePlan(true);
            }
            ApiSubscription saved = subscriptionRepo.save(sub);
            log.info("Subscription recycled: id={}, apiKey={}, status={}", saved.getId(), saved.getApiKey(), saved.getStatus());
            return SubscriptionMapper.toDTO(saved);
        }

        ApiSubscription subscription = ApiSubscription.builder().apiId(request.getApiId()).planId(request.getPlanId()).consumerId(consumerId).subscriptionType(plan.getName()).status(initialStatus).apiKey(apiKey).startDate(startDate).endDate(endDate).hasUsedFreePlan(isFree).build();
        ApiSubscription saved = subscriptionRepo.save(subscription);
        log.info("Subscription created successfully: id={}, apiKey={}, status={}", saved.getId(), saved.getApiKey(), saved.getStatus());
        return SubscriptionMapper.toDTO(saved);
    }

    @Transactional
    public SubscriptionResponse cancel(Integer consumerId, Integer subscriptionId) {
        log.info("Consumer {} cancelling subscription {}", consumerId, subscriptionId);

        ApiSubscription subscription = subscriptionRepo.findById(subscriptionId).orElseThrow(() -> new ResourceNotFoundException(messageSource.getMessage("error.subscription.id.not.found", new Object[]{subscriptionId}, Locale.ENGLISH)));
        if (!subscription.getConsumerId().equals(consumerId)) {
            log.warn("Consumer {} attempted to cancel subscription {} owned by {}", consumerId, subscriptionId, subscription.getConsumerId());
            throw new IllegalArgumentException(messageSource.getMessage("error.not.authorized.cancel", null, Locale.ENGLISH));
        }
        if ("CANCELLED".equals(subscription.getStatus())) {
            throw new IllegalArgumentException(messageSource.getMessage("error.subscription.already.cancelled", null, Locale.ENGLISH));
        }

        subscription.setCancelAtPeriodEnd(true);
        ApiSubscription updated = subscriptionRepo.save(subscription);
        log.info("Subscription {} marked to cancel at period end for consumer {}", subscriptionId, consumerId);
        return SubscriptionMapper.toDTO(updated);
    }

    public List<SubscriptionResponse> getMySubscriptions(Integer consumerId) {
        log.debug("Fetching all subscriptions for consumer {}", consumerId);
        return subscriptionRepo.findByConsumerId(consumerId).stream().map(this::enrichWithPlanDetails).collect(Collectors.toList());
    }

    public SubscriptionResponse getSubscriptionById(Integer consumerId, Integer subscriptionId) {
        log.debug("Fetching subscription {} for consumer {}", subscriptionId, consumerId);
        ApiSubscription subscription = subscriptionRepo.findById(subscriptionId).orElseThrow(() -> new ResourceNotFoundException(messageSource.getMessage("error.subscription.id.not.found", new Object[]{subscriptionId}, Locale.ENGLISH)));
        if (!subscription.getConsumerId().equals(consumerId)) {
            throw new IllegalArgumentException(messageSource.getMessage("error.not.authorized.view", null, Locale.ENGLISH));
        }
        return enrichWithPlanDetails(subscription);
    }

    @Override
    public ApiSubscription getSubscriptionEntityById(Integer subscriptionId) {
        return subscriptionRepo.findById(subscriptionId).orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));
    }

    @Override
    @Transactional
    public void activateSubscription(Integer subscriptionId) {
        ApiSubscription subscription = getSubscriptionEntityById(subscriptionId);
        if ("PENDING_PAYMENT".equals(subscription.getStatus())) {
            subscription.setStatus("ACTIVE");
            subscription.setStartDate(LocalDate.now()); 

            try {
                PlanResponse plan = apiCatalogClient.getPlanById(subscription.getPlanId());
                subscription.setEndDate(computeEndDate(plan.getDurationDays(), subscription.getStartDate()));
            } catch (Exception e) {
                log.warn("Failed to fetch plan {} to compute end date during activation", subscription.getPlanId());
            }
            
            subscriptionRepo.save(subscription);
            log.info("Subscription {} activated successfully", subscriptionId);
        }
    }

    public SubscriptionResponse validateApiKey(String apiKey) {
        log.debug("Validating API key: {}", apiKey);
        ApiSubscription subscription = subscriptionRepo.findByApiKey(apiKey).orElseThrow(() -> new ResourceNotFoundException(messageSource.getMessage("error.invalid.api.key", new Object[]{apiKey}, Locale.ENGLISH)));

        if ("CANCELLED".equals(subscription.getStatus())) {
            throw new IllegalArgumentException(messageSource.getMessage("error.subscription.cancelled", null, Locale.ENGLISH));
        }
        if ("EXPIRED".equals(subscription.getStatus())) {
            throw new IllegalArgumentException(messageSource.getMessage("error.api.key.expired", null, Locale.ENGLISH));
        }
        if (!"ACTIVE".equals(subscription.getStatus())) {
            throw new IllegalArgumentException(messageSource.getMessage("error.api.key.inactive.status", new Object[]{subscription.getStatus()}, Locale.ENGLISH));
        }

        if (subscription.getEndDate() != null && subscription.getEndDate().isBefore(LocalDate.now())) {
            subscription.setStatus("EXPIRED");
            subscriptionRepo.save(subscription);
            throw new IllegalArgumentException(messageSource.getMessage("error.api.key.expired", null, Locale.ENGLISH));
        }

        return enrichWithPlanDetails(subscription);
    }

    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void expireSubscriptions() {
        List<ApiSubscription> expired = subscriptionRepo.findExpiredSubscriptions(LocalDate.now());
        if (!expired.isEmpty()) {
            log.info("Expiring {} subscriptions", expired.size());
            expired.forEach(s -> {
                s.setStatus("EXPIRED");
                log.debug("Expiring subscription id={} for consumer={}", s.getId(), s.getConsumerId());
            });
            subscriptionRepo.saveAll(expired);
        }
    }

    private LocalDate computeEndDate(Integer durationDays, LocalDate startDate) {
        if (durationDays == null || durationDays <= 0) {
            return null;
        }
        return startDate.plusDays(durationDays);
    }

    private String generateApiKey(Integer consumerId, Integer apiId) {
        return "key-" + consumerId + "-" + apiId + "-" + UUID.randomUUID().toString().replace("-", "");
    }

    private SubscriptionResponse enrichWithPlanDetails(ApiSubscription subscription) {
        SubscriptionResponse response = SubscriptionMapper.toDTO(subscription);
        int requestLimit = 0;
        long currentUsage = 0;
        PlanResponse plan = null;

        try {
            ApiCatalogResponse api = apiCatalogClient.getApiById(subscription.getApiId());
            if (api != null) {
                response.setApiName(api.getName());
                response.setApiStatus(api.getStatus());
                response.setPublisherName(api.getPublisherName());
            }
        } catch (Exception e) {
            log.warn("Failed to fetch API details for apiId: {}", subscription.getApiId());
        }

        try {
            plan = apiCatalogClient.getPlanById(subscription.getPlanId());
            response.setPlanName(plan.getName());
            response.setRequestLimit(plan.getRequestLimit());
            requestLimit = plan.getRequestLimit();
        } catch (Exception e) {
            log.warn("Failed to fetch plan details for planId: {}", subscription.getPlanId());
        }

        try {
            LocalDateTime fromDate = subscription.getStartDate() != null ? subscription.getStartDate().atStartOfDay() : LocalDateTime.of(2000, 1, 1, 0, 0);

            boolean isFree = response.getPlanName() != null && response.getPlanName().toLowerCase().contains("free");
            if (isFree && plan != null && plan.getDurationDays() != null && plan.getDurationDays() > 0 && subscription.getStartDate() != null) {
                LocalDate cycleStart = subscription.getStartDate();
                LocalDate today = LocalDate.now();
                while (!cycleStart.plusDays(plan.getDurationDays()).isAfter(today)) {
                    cycleStart = cycleStart.plusDays(plan.getDurationDays());
                }
                fromDate = cycleStart.atStartOfDay();
            }

            if (subscription.getResetQuotaAt() != null && subscription.getResetQuotaAt().isAfter(fromDate)) {
                fromDate = subscription.getResetQuotaAt();
            }

            currentUsage = apiUsageRepo.countUsageByConsumerAndApi(subscription.getConsumerId(), subscription.getApiId(), fromDate);
            log.info("Computed usage for consumer={}, api={}: count={} (since {})", subscription.getConsumerId(), subscription.getApiId(), currentUsage, fromDate);
            response.setCurrentUsage(currentUsage);
        } catch (Exception e) {
            log.warn("Failed to compute usage for consumer: {}, api: {}", subscription.getConsumerId(), subscription.getApiId(), e);
            response.setCurrentUsage(0L);
        }

        long remainingQuota = -1;
        if (requestLimit > 0 && requestLimit != -1) {
            remainingQuota = Math.max(0, requestLimit - currentUsage);
        }
        response.setRemainingQuota(remainingQuota);

        boolean isExpired = false;
        if (subscription.getEndDate() != null && subscription.getEndDate().isBefore(LocalDate.now())) {
            isExpired = true;
        }
        response.setIsExpired(isExpired);

        boolean isQuotaExhausted = requestLimit > 0 && requestLimit != -1 && remainingQuota <= 0;
        response.setIsQuotaExhausted(isQuotaExhausted);

        boolean needsRenewal = isExpired || isQuotaExhausted;
        response.setNeedsRenewal(needsRenewal);

        return response;
    }

    public SubscriptionResponse getApiKeyStatus(String apiKey) {
        ApiSubscription subscription = subscriptionRepo.findByApiKey(apiKey).orElseThrow(() -> new ResourceNotFoundException(messageSource.getMessage("error.invalid.api.key", new Object[]{apiKey}, Locale.ENGLISH)));
        if (subscription.getEndDate() != null && subscription.getEndDate().isBefore(LocalDate.now())) {
            subscription.setStatus("EXPIRED");
            subscriptionRepo.save(subscription);
        }
        return enrichWithPlanDetails(subscription);
    }

    public boolean hasActiveSubscription(Integer consumerId, Integer apiId) {
        if (consumerId == null || apiId == null) {
            return false;
        }
        return subscriptionRepo.existsByApiIdAndConsumerIdAndStatus(apiId, consumerId, "ACTIVE");
    }

    @Override
    public boolean hasActiveSubscriptionsForApi(Integer apiId) {
        if (apiId == null) return false;
        return subscriptionRepo.existsByApiIdAndStatus(apiId, "ACTIVE");
    }

    @Override
    @Transactional
    public void revokeSubscriptionsByApi(Integer apiId) {
        log.info("Revoking all subscriptions for deleted API {}", apiId);
        List<ApiSubscription> subs = subscriptionRepo.findByApiId(apiId);
        if (subs.isEmpty()) {
            log.info("No subscriptions found for API {}", apiId);
            return;
        }
        subs.forEach(s -> {
            if (!"API_DELETED".equals(s.getStatus())) {
                log.debug("Setting subscription id={} (consumer={}) to API_DELETED", s.getId(), s.getConsumerId());
                s.setStatus("API_DELETED");
            }
        });
        subscriptionRepo.saveAll(subs);
        log.info("Revoked {} subscriptions for API {}", subs.size(), apiId);
    }

    @Override
    @Transactional
    public SubscriptionResponse renewSubscription(Integer consumerId, Integer subscriptionId, Integer newPlanId) {
        log.info("Consumer {} renewing subscription {} with new plan {}", consumerId, subscriptionId, newPlanId);

        ApiSubscription subscription = subscriptionRepo.findById(subscriptionId).orElseThrow(() -> new ResourceNotFoundException(messageSource.getMessage("error.subscription.id.not.found", new Object[]{subscriptionId}, Locale.ENGLISH)));

        if (!subscription.getConsumerId().equals(consumerId)) {
            log.warn("Consumer {} attempted to renew subscription {} owned by {}", consumerId, subscriptionId, subscription.getConsumerId());
            throw new IllegalArgumentException(messageSource.getMessage("error.not.authorized.renew", null, Locale.ENGLISH));
        }

        try {
            ApiCatalogResponse api = apiCatalogClient.getApiById(subscription.getApiId());
            if (api != null && ("DEPRECATED".equals(api.getStatus()) || "DELETED".equals(api.getStatus()))) {
                throw new IllegalArgumentException("Cannot renew subscription for a " + api.getStatus().toLowerCase() + " API. This API is no longer available.");
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Failed to check API status for apiId {}: {}", subscription.getApiId(), e.getMessage());
        }

        PlanResponse plan = apiCatalogClient.getPlanById(newPlanId);
        if (plan == null) {
            throw new ResourceNotFoundException(messageSource.getMessage("plan.not.found", new Object[]{newPlanId}, Locale.ENGLISH));
        }

        boolean isFree = plan.getName().toLowerCase().contains("free") || (plan.getPrice() != null && plan.getPrice().compareTo(java.math.BigDecimal.ZERO) == 0);

        if (isFree && subscription.isHasUsedFreePlan()) {
            throw new IllegalArgumentException("You have already used the Free plan for this API and cannot subscribe to it again.");
        }

        LocalDate startDate = LocalDate.now();
        LocalDate endDate = computeEndDate(plan.getDurationDays(), startDate);

        subscription.setPlanId(newPlanId);
        subscription.setSubscriptionType(plan.getName());
        subscription.setStatus("ACTIVE");
        subscription.setStartDate(startDate);
        subscription.setEndDate(endDate);
        subscription.setResetQuotaAt(LocalDateTime.now());
        subscription.setCancelAtPeriodEnd(false); 
        subscription.setApiKey(generateApiKey(consumerId, subscription.getApiId()));
        
        if (isFree) {
            subscription.setHasUsedFreePlan(true);
        }

        ApiSubscription saved = subscriptionRepo.save(subscription);
        log.info("Subscription renewed: id={}, new apiKey={}, new startDate={}, new endDate={}", 
                saved.getId(), saved.getApiKey(), saved.getStartDate(), saved.getEndDate());
        return enrichWithPlanDetails(saved);
    }

    @Override
    @Transactional
    public SubscriptionResponse regenerateApiKey(Integer consumerId, Integer subscriptionId) {
        log.info("Consumer {} requesting API key regeneration for subscription {}", consumerId, subscriptionId);
        
        ApiSubscription subscription = subscriptionRepo.findById(subscriptionId).orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));
                
        if (!subscription.getConsumerId().equals(consumerId)) {
            throw new IllegalArgumentException("Not authorized to modify this subscription");
        }
        
        if ("CANCELLED".equals(subscription.getStatus()) || "API_DELETED".equals(subscription.getStatus())) {
            throw new IllegalArgumentException("Cannot regenerate API key for inactive subscription");
        }

        subscription.setApiKey(generateApiKey(consumerId, subscription.getApiId()));
        ApiSubscription saved = subscriptionRepo.save(subscription);
        
        log.info("API key regenerated for subscription {}", subscriptionId);
        return enrichWithPlanDetails(saved);
    }

    public List<SubscriberResponse> getSubscribersByApi(Integer apiId) {
        List<ApiSubscription> subs = subscriptionRepo.findByApiId(apiId);

        List<Integer> consumerIds = subs.stream().map(ApiSubscription::getConsumerId).distinct().collect(Collectors.toList());
        
        Map<Integer, UserInfoResponse> userMap = Map.of();
        try {
            if (!consumerIds.isEmpty()) {
                userMap = authClient.getUsersBatch(consumerIds);
            }
        } catch (Exception e) {
            log.warn("Failed to fetch subscriber details: {}", e.getMessage());
        }
        
        final Map<Integer, UserInfoResponse> finalUserMap = userMap;
        return subs.stream().map(sub -> {
            SubscriberResponse.SubscriberResponseBuilder builder = SubscriberResponse.builder().consumerId(sub.getConsumerId()).subscriptionId(sub.getId()).status(sub.getStatus()).startDate(sub.getStartDate() != null ? sub.getStartDate().toString() : null).endDate(sub.getEndDate() != null ? sub.getEndDate().toString() : null).cancelAtPeriodEnd(sub.isCancelAtPeriodEnd());
            
            UserInfoResponse userInfo = finalUserMap.get(sub.getConsumerId());
            if (userInfo != null) {
                builder.consumerName(userInfo.getName());
                builder.consumerEmail(userInfo.getEmail());
            }
            
            try {
                PlanResponse plan = apiCatalogClient.getPlanById(sub.getPlanId());
                builder.planName(plan.getName());
                builder.requestLimit(plan.getRequestLimit());
                
                LocalDateTime fromDate = sub.getStartDate() != null ? sub.getStartDate().atStartOfDay() : LocalDateTime.of(2000, 1, 1, 0, 0);
                long usage = apiUsageRepo.countByApiKeyAfter(sub.getApiKey(), fromDate);
                builder.currentUsage(usage);
                if (plan.getRequestLimit() > 0 && plan.getRequestLimit() != -1) {
                    builder.remainingQuota(Math.max(0, plan.getRequestLimit() - usage));
                } else {
                    builder.remainingQuota(-1L);
                }
            } catch (Exception e) {
                log.warn("Failed to enrich subscriber {} details", sub.getId());
            }
            
            return builder.build();
        }).collect(Collectors.toList());
    }
}
