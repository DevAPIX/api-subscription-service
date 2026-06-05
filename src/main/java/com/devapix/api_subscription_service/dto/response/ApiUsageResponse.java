package com.devapix.api_subscription_service.dto.response;

import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ApiUsageResponse {

    private Long id;
    private Integer apiId;
    private Integer consumerId;
    private String consumerName;
    private String consumerEmail;
    private String apiKey;
    private String endpoint;
    private LocalDateTime requestTime;
    private Integer statusCode;
    private Long responseTimeMs;
    private String httpMethod;
    private String ipAddress;
}
