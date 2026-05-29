package com.devapix.api_subscription_service.service.impl;

import com.devapix.api_subscription_service.dto.SubscribeRequest;
import com.devapix.api_subscription_service.dto.response.ApiCatalogResponse;
import com.devapix.api_subscription_service.dto.response.SubscriptionResponse;
import com.devapix.api_subscription_service.exception.DuplicateSubscriptionException;
import com.devapix.api_subscription_service.exception.ResourceNotFoundException;
import com.devapix.api_subscription_service.mapper.SubscriptionMapper;
import com.devapix.api_subscription_service.model.ApiSubscription;
import com.devapix.api_subscription_service.repo.ApiSubscriptionRepo;
import com.devapix.api_subscription_service.client.ApiCatalogClient;
import com.devapix.api_subscription_service.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionServiceImpl implements SubscriptionService {
    private final ApiSubscriptionRepo subscriptionRepo;
    private final ApiCatalogClient apiCatalogClient;
    private final MessageSource messageSource;

    @Transactional
    public SubscriptionResponse subscribe(Integer consumerId, SubscribeRequest request) {
        log.info("Consumer {} subscribing to API {} with type {}", consumerId, request.getApiId(), request.getSubscriptionType());

        if (subscriptionRepo.existsByApiIdAndConsumerIdAndStatus(request.getApiId(), consumerId, "ACTIVE")) {
            log.warn("Consumer {} already has an ACTIVE subscription to API {}", consumerId, request.getApiId());
            throw new DuplicateSubscriptionException(messageSource.getMessage("error.duplicate.subscription", null, Locale.ENGLISH));
        }

        ApiCatalogResponse api = apiCatalogClient.getApiById(request.getApiId());
        log.debug("API {} fetched from catalog: name={}, price={}", api.getId(), api.getName(), api.getPrice());

        if (api.getOwnerId() != null && api.getOwnerId().equals(consumerId)) {
            log.warn("Consumer {} attempted to subscribe to their own API {}", consumerId, request.getApiId());
            throw new IllegalArgumentException(messageSource.getMessage("error.owner.cannot.subscribe", null, Locale.ENGLISH));
        }

        String type = request.getSubscriptionType().toUpperCase();
        validateSubscriptionType(type, api);
        LocalDate startDate = LocalDate.now();
        LocalDate endDate = computeEndDate(type, startDate);
        String apiKey = generateApiKey(consumerId, request.getApiId());

        ApiSubscription subscription = ApiSubscription.builder().apiId(request.getApiId()).consumerId(consumerId)
                .subscriptionType(type).status("ACTIVE").apiKey(apiKey).startDate(startDate).endDate(endDate).build();
        ApiSubscription saved = subscriptionRepo.save(subscription);
        log.info("Subscription created successfully: id={}, apiKey={}", saved.getId(), saved.getApiKey());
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
        subscription.setStatus("CANCELLED");
        ApiSubscription updated = subscriptionRepo.save(subscription);
        log.info("Subscription {} cancelled for consumer {}", subscriptionId, consumerId);
        return SubscriptionMapper.toDTO(updated);
    }


    public List<SubscriptionResponse> getMySubscriptions(Integer consumerId) {
        log.debug("Fetching all subscriptions for consumer {}", consumerId);
        return subscriptionRepo.findByConsumerId(consumerId).stream().map(SubscriptionMapper::toDTO).collect(Collectors.toList());
    }

    public SubscriptionResponse getSubscriptionById(Integer consumerId, Integer subscriptionId) {
        log.debug("Fetching subscription {} for consumer {}", subscriptionId, consumerId);
        ApiSubscription subscription = subscriptionRepo.findById(subscriptionId).orElseThrow(() -> new ResourceNotFoundException(messageSource.getMessage("error.subscription.id.not.found", new Object[]{subscriptionId}, Locale.ENGLISH)));
        if (!subscription.getConsumerId().equals(consumerId)) {
            throw new IllegalArgumentException(messageSource.getMessage("error.not.authorized.view", null, Locale.ENGLISH));
        }
        return SubscriptionMapper.toDTO(subscription);
    }


    public SubscriptionResponse validateApiKey(String apiKey) {
        log.debug("Validating API key: {}", apiKey);
        ApiSubscription subscription = subscriptionRepo.findByApiKey(apiKey).orElseThrow(() -> new ResourceNotFoundException(messageSource.getMessage("error.invalid.api.key", new Object[]{apiKey}, Locale.ENGLISH)));
        if (!"ACTIVE".equals(subscription.getStatus())) {
            throw new IllegalArgumentException(messageSource.getMessage("error.api.key.inactive.status", new Object[]{subscription.getStatus()}, Locale.ENGLISH));
        }
        if (subscription.getEndDate() != null && subscription.getEndDate().isBefore(LocalDate.now())) {
            subscription.setStatus("EXPIRED");
            subscriptionRepo.save(subscription);
            throw new IllegalArgumentException(messageSource.getMessage("error.api.key.expired", null, Locale.ENGLISH));
        }
        return SubscriptionMapper.toDTO(subscription);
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


    private void validateSubscriptionType(String type, ApiCatalogResponse api) {
        if (!List.of("FREE", "MONTHLY", "YEARLY").contains(type)) {
            throw new IllegalArgumentException(messageSource.getMessage("error.invalid.subscription.type", new Object[]{type}, Locale.ENGLISH));
        }
        if ("FREE".equals(type) && api.getPrice() > 0) {
            throw new IllegalArgumentException(messageSource.getMessage("error.paid.api.only", null, Locale.ENGLISH));
        }
    }

    private LocalDate computeEndDate(String type, LocalDate startDate) {
        return switch (type) {
            case "FREE"    -> null;
            case "MONTHLY" -> startDate.plusMonths(1);
            case "YEARLY"  -> startDate.plusYears(1);
            default        -> null;
        };
    }

    private String generateApiKey(Integer consumerId, Integer apiId) {
        return "key-" + consumerId + "-" + apiId + "-" + UUID.randomUUID().toString().replace("-", "");
    }

    public SubscriptionResponse getApiKeyStatus(String apiKey) {
        ApiSubscription subscription = subscriptionRepo.findByApiKey(apiKey).orElseThrow(() -> new ResourceNotFoundException(messageSource.getMessage("error.invalid.api.key", new Object[]{apiKey}, Locale.ENGLISH)));
        if (subscription.getEndDate() != null && subscription.getEndDate().isBefore(LocalDate.now())) {
            subscription.setStatus("EXPIRED");
            subscriptionRepo.save(subscription);
        }
        return SubscriptionMapper.toDTO(subscription);
    }

    public boolean hasActiveSubscription(Integer consumerId, Integer apiId) {
        if (consumerId == null || apiId == null) {
            return false;
        }
        return subscriptionRepo.existsByApiIdAndConsumerIdAndStatus(apiId, consumerId, "ACTIVE");
    }
}
