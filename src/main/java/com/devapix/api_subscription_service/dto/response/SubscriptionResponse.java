package com.devapix.api_subscription_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.Date;

@Data
@Builder
public class SubscriptionResponse {

    private Integer id;
    private Integer apiId;
    private Integer consumerId;
    private String subscriptionType;
    private String status;
    private String apiKey;
    private LocalDate startDate;
    private LocalDate endDate;
    private Date createdAt;
    private Date updatedAt;
}
