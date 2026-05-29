package com.devapix.api_subscription_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ApiUsageResponse {

    private Long id;
    private Integer apiId;
    private Integer consumerId;
    private String apiKey;
    private String endpoint;
    private LocalDateTime requestTime;
    private Integer statusCode;
    private Long responseTimeMs;
    private String httpMethod;
    private String ipAddress;
}
