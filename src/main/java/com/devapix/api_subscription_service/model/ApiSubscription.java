package com.devapix.api_subscription_service.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.util.Date;

@Entity
@Table(name = "api_subscriptions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"api_id", "consumer_id"}))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "api_id", nullable = false)
    private Integer apiId;

    @Column(name = "consumer_id", nullable = false)
    private Integer consumerId;

    @Column(name = "subscription_type", nullable = false)
    private String subscriptionType;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "api_key", nullable = false, unique = true)
    private String apiKey;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Date createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Date updatedAt;
}
