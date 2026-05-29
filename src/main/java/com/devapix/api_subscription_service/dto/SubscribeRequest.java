package com.devapix.api_subscription_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SubscribeRequest {

    @NotNull(message = "{api.id.null}")
    private Integer apiId;

    @NotBlank(message = "{subscription.type.blank}")
    private String subscriptionType;
}