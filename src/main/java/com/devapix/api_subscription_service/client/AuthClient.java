package com.devapix.api_subscription_service.client;

import java.util.List;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "AUTH-SERVICE")
public interface AuthClient {

    @GetMapping("/auth/internal/users/batch")
    Map<Integer, UserInfoResponse> getUsersBatch(@RequestParam("ids") List<Integer> ids);
}
