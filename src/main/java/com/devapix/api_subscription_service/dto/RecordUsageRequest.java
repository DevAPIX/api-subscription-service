package com.devapix.api_subscription_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RecordUsageRequest {

    @NotBlank(message = "{api.key.blank}")
    private String apiKey;

    @NotBlank(message = "{endpoint.blank}")
    private String endpoint;

    @NotNull(message = "{status.code.null}")
    private Integer statusCode;

    private Long responseTimeMs;

    private String httpMethod;

    private String ipAddress;
}