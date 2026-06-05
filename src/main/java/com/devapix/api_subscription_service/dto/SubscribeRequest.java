package com.devapix.api_subscription_service.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SubscribeRequest {

    @NotNull(message = "{api.id.null}")
    private Integer apiId;

    @NotNull(message = "{plan.id.null}")
    private Integer planId;
}