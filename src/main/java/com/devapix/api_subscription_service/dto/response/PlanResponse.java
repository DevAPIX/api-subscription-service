package com.devapix.api_subscription_service.dto.response;

import java.math.BigDecimal;
import java.util.Date;
import lombok.Data;

@Data
public class PlanResponse {

    private Integer id;
    private Integer apiId;
    private String name;
    private String description;
    private BigDecimal price;
    private Integer requestLimit;
    private Integer durationDays;
    private Boolean isCustomPricing;
    private Boolean isActive;
    private Date createdAt;
    private Date updatedAt;
}
