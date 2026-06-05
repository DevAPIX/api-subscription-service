package com.devapix.api_subscription_service.client;


import com.devapix.api_subscription_service.dto.response.ApiCatalogResponse;
import com.devapix.api_subscription_service.dto.response.PlanResponse;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "API-CATALOG-SERVICE")
public interface ApiCatalogClient {
    @GetMapping("/api-catalog/internal/apis/{apiId}")
    ApiCatalogResponse getApiById(@PathVariable("apiId") Integer apiId);

    @GetMapping("/api-catalog/internal/apis/{apiId}/plans")
    List<PlanResponse> getPlansByApiId(@PathVariable("apiId") Integer apiId);

    @GetMapping("/api-catalog/internal/plans/{planId}")
    PlanResponse getPlanById(@PathVariable("planId") Integer planId);
}
