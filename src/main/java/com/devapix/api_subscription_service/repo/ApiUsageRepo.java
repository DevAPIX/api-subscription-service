package com.devapix.api_subscription_service.repo;

import com.devapix.api_subscription_service.model.ApiUsage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ApiUsageRepo extends JpaRepository<ApiUsage, Long> {

    Page<ApiUsage> findByConsumerId(Integer consumerId, Pageable pageable);

    Page<ApiUsage> findByApiId(Integer apiId, Pageable pageable);

    Page<ApiUsage> findByApiKey(String apiKey, Pageable pageable);

    @Query("""
        SELECT COUNT(u) FROM ApiUsage u
        WHERE u.apiKey = :apiKey
        AND u.requestTime >= :from
    """)
    long countByApiKeyAfter(@Param("apiKey") String apiKey,@Param("from") LocalDateTime from);

    @Query("""
        SELECT COUNT(u) FROM ApiUsage u
        WHERE u.consumerId = :consumerId
        AND u.apiId = :apiId
        AND u.requestTime >= :from
    """)
    long countUsageByConsumerAndApi(@Param("consumerId") Integer consumerId, @Param("apiId") Integer apiId, @Param("from") LocalDateTime from);

    @Query("""
        SELECT u FROM ApiUsage u
        WHERE u.apiId = :apiId
        AND u.requestTime BETWEEN :from AND :to
    """)
    List<ApiUsage> findByApiIdBetween(@Param("apiId") Integer apiId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
        SELECT u.statusCode, COUNT(u) FROM ApiUsage u
        WHERE u.apiKey = :apiKey
        GROUP BY u.statusCode
    """)
    List<Object[]> countByStatusCodeForKey(@Param("apiKey") String apiKey);
}
