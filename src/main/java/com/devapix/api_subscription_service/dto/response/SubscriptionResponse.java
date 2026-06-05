package com.devapix.api_subscription_service.dto.response;

import java.time.LocalDate;
import java.util.Date;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SubscriptionResponse {

    private Integer id;
    private Integer apiId;
    private Integer planId;
    private Integer consumerId;
    private String subscriptionType;
    private String status;
    private String apiKey;
    private LocalDate startDate;
    private LocalDate endDate;
    private Date createdAt;
    private Date updatedAt;
    private String planName;
    private Integer requestLimit;
    private Long currentUsage;
    private Long remainingQuota;
    private Boolean needsRenewal;
    private Boolean isExpired;
    private Boolean isQuotaExhausted;
    private Boolean cancelAtPeriodEnd;
    private String apiName;
    private String publisherName;
    private String apiStatus;
    private Boolean hasUsedFreePlan;
}
