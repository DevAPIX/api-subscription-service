package com.devapix.api_subscription_service.service;


import com.devapix.api_subscription_service.dto.RecordUsageRequest;
import com.devapix.api_subscription_service.dto.response.ApiUsageResponse;
import com.devapix.api_subscription_service.dto.response.UsageStatsResponse;
import org.springframework.data.domain.Page;

public interface ApiUsageService {

    ApiUsageResponse recordUsage(RecordUsageRequest request);
    Page<ApiUsageResponse> getMyUsage(Integer consumerId, int page, int size);
    Page<ApiUsageResponse> getUsageByApiKey(String apiKey, int page, int size);
    Page<ApiUsageResponse> getUsageByApiId(Integer apiId, int page, int size);
    UsageStatsResponse getStats(String apiKey);
}
