package com.devapix.api_subscription_service.dto.payment;


import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreatePaymentRequest {

    @NotNull
    private Integer subscriptionId;

    @NotNull
    private Integer apiId;

    @NotNull
    private Integer planId;

    private String paymentType; 
}
