package com.devapix.api_subscription_service.dto.payment;


import java.math.BigDecimal;
import java.util.Date;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PaymentResponse {
    private Integer id;
    private Integer subscriptionId;
    private Integer consumerId;
    private Integer apiId;
    private Integer planId;
    private String razorpayOrderId;
    private String razorpayPaymentId;
    private BigDecimal amount;
    private String currency;
    private String status;
    private String paymentType;
    private Date createdAt;
}
