package com.devapix.api_subscription_service.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SubscriberResponse {
    private Integer consumerId;
    private String consumerName;
    private String consumerEmail;
    private Integer subscriptionId;
    private String planName;
    private String status;
    private String startDate;
    private String endDate;
    private Integer requestLimit;
    private Long currentUsage;
    private Long remainingQuota;
    private Boolean cancelAtPeriodEnd;
}
