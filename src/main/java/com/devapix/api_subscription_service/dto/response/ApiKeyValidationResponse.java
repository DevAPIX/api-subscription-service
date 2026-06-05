package com.devapix.api_subscription_service.dto.response;


import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ApiKeyValidationResponse {
    private String status;
    private Integer consumerId;
    private Integer apiId;
}
