package com.devapix.api_subscription_service.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.*;

@Entity
@Table(name = "api_usage", schema = "public", indexes = {@Index(name = "idx_api_usage_api_id", columnList = "api_id"), @Index(name = "idx_api_usage_consumer_id", columnList = "consumer_id"),
    @Index(name = "idx_api_usage_api_key", columnList = "api_key"), @Index(name = "idx_api_usage_request_time", columnList = "request_time")})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiUsage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "api_id", nullable = false)
    private Integer apiId;

    @Column(name = "consumer_id", nullable = false)
    private Integer consumerId;

    @Column(name = "api_key", nullable = false)
    private String apiKey;

    @Column(name = "endpoint", nullable = false)
    private String endpoint;

    @Column(name = "request_time", nullable = false)
    private LocalDateTime requestTime;

    @Column(name = "status_code", nullable = false)
    private Integer statusCode;

    @Column(name = "response_time_ms")
    private Long responseTimeMs;

    @Column(name = "http_method")
    private String httpMethod;

    @Column(name = "ip_address")
    private String ipAddress;
}
