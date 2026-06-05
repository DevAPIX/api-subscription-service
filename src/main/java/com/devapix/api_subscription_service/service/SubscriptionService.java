package com.devapix.api_subscription_service.service;


import com.devapix.api_subscription_service.dto.SubscribeRequest;
import com.devapix.api_subscription_service.dto.response.SubscriptionResponse;
import java.util.List;

public interface SubscriptionService {

    SubscriptionResponse subscribe(Integer consumerId, SubscribeRequest request);
    SubscriptionResponse cancel(Integer consumerId, Integer subscriptionId);
    List<SubscriptionResponse> getMySubscriptions(Integer consumerId);
    SubscriptionResponse getSubscriptionById(Integer consumerId, Integer subscriptionId);
    com.devapix.api_subscription_service.model.ApiSubscription getSubscriptionEntityById(Integer subscriptionId);
    void activateSubscription(Integer subscriptionId);
    SubscriptionResponse validateApiKey(String apiKey);
    SubscriptionResponse getApiKeyStatus(String apiKey);
    boolean hasActiveSubscription(Integer consumerId, Integer apiId);
    boolean hasActiveSubscriptionsForApi(Integer apiId);
    void revokeSubscriptionsByApi(Integer apiId);
    SubscriptionResponse renewSubscription(Integer consumerId, Integer subscriptionId, Integer newPlanId);
    SubscriptionResponse regenerateApiKey(Integer consumerId, Integer subscriptionId);
}
