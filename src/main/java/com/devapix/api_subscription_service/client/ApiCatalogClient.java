package com.devapix.api_subscription_service.client;

import com.devapix.api_subscription_service.dto.response.ApiCatalogResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "api-catalog-service", url = "${services.api-catalog.base-url:http://localhost:8082}")
public interface ApiCatalogClient {
    @GetMapping("/api-catalog/internal/apis/{apiId}")
    ApiCatalogResponse getApiById(@PathVariable("apiId") Integer apiId);
}
