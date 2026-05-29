package com.devapix.api_subscription_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Data
@Builder
public class UsageStatsResponse {

    private String apiKey;
    private Integer apiId;
    private Integer consumerId;
    private long totalRequests;
    private long requestsLast24Hours;
    private long requestsLast7Days;
    private long requestsLast30Days;
    private Map<Integer, Long> statusCodeBreakdown;
    private int requestLimit;
    private long remainingRequests;
}
