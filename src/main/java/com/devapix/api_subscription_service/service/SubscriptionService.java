package com.devapix.api_subscription_service.service;

import com.devapix.api_subscription_service.dto.SubscribeRequest;
import com.devapix.api_subscription_service.dto.response.SubscriptionResponse;

import java.util.List;

public interface SubscriptionService {

    SubscriptionResponse subscribe(Integer consumerId, SubscribeRequest request);
    SubscriptionResponse cancel(Integer consumerId, Integer subscriptionId);
    List<SubscriptionResponse> getMySubscriptions(Integer consumerId);
    SubscriptionResponse getSubscriptionById(Integer consumerId, Integer subscriptionId);
    SubscriptionResponse validateApiKey(String apiKey);
    SubscriptionResponse getApiKeyStatus(String apiKey);
    boolean hasActiveSubscription(Integer consumerId, Integer apiId);

}
