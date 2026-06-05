package com.devapix.api_subscription_service.mapper;

import com.devapix.api_subscription_service.dto.response.ApiUsageResponse;
import com.devapix.api_subscription_service.dto.response.SubscriptionResponse;
import com.devapix.api_subscription_service.model.ApiSubscription;
import com.devapix.api_subscription_service.model.ApiUsage;

public class SubscriptionMapper {

    public static SubscriptionResponse toDTO(ApiSubscription subscription) {
        return SubscriptionResponse.builder().id(subscription.getId()).apiId(subscription.getApiId()).planId(subscription.getPlanId()).consumerId(subscription.getConsumerId()).subscriptionType(subscription.getSubscriptionType()).status(subscription.getStatus()).apiKey(subscription.getApiKey()).startDate(subscription.getStartDate()).endDate(subscription.getEndDate()).cancelAtPeriodEnd(subscription.isCancelAtPeriodEnd()).hasUsedFreePlan(subscription.isHasUsedFreePlan()).createdAt(subscription.getCreatedAt()).updatedAt(subscription.getUpdatedAt()).build();
    }

    public static ApiUsageResponse toUsageDTO(ApiUsage usage) {
        return ApiUsageResponse.builder().id(usage.getId()).apiId(usage.getApiId()).consumerId(usage.getConsumerId()).apiKey(usage.getApiKey()).endpoint(usage.getEndpoint()).requestTime(usage.getRequestTime()).statusCode(usage.getStatusCode()).responseTimeMs(usage.getResponseTimeMs()).httpMethod(usage.getHttpMethod()).ipAddress(usage.getIpAddress()).build();
    }
}
