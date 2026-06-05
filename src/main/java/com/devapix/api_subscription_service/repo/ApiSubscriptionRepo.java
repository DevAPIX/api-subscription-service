package com.devapix.api_subscription_service.repo;

import com.devapix.api_subscription_service.model.ApiSubscription;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApiSubscriptionRepo extends JpaRepository<ApiSubscription, Integer> {

    Optional<ApiSubscription> findByApiIdAndConsumerId(Integer apiId, Integer consumerId);

    Optional<ApiSubscription> findByApiKey(String apiKey);

    List<ApiSubscription> findByConsumerId(Integer consumerId);

    List<ApiSubscription> findByApiId(Integer apiId);

    boolean existsByApiIdAndConsumerId(Integer apiId, Integer consumerId);
    
    boolean existsByApiIdAndConsumerIdAndStatus(Integer apiId, Integer consumerId, String status);

    boolean existsByApiIdAndStatus(Integer apiId, String status);

    boolean existsByApiIdAndConsumerIdAndSubscriptionTypeIgnoreCase(Integer apiId, Integer consumerId, String subscriptionType);

    @Query("""
        SELECT s FROM ApiSubscription s
        WHERE s.status = 'ACTIVE'
        AND s.endDate IS NOT NULL
        AND s.endDate < :today
    """)
    List<ApiSubscription> findExpiredSubscriptions(@Param("today") LocalDate today);

    @Query("""
        SELECT s FROM ApiSubscription s
        WHERE s.consumerId = :consumerId
        AND s.status = 'ACTIVE'
    """)
    List<ApiSubscription> findActiveByConsumerId(@Param("consumerId") Integer consumerId);
}
