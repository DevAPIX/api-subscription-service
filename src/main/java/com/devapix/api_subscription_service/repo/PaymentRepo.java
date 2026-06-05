package com.devapix.api_subscription_service.repo;

import com.devapix.api_subscription_service.model.Payment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PaymentRepo extends JpaRepository<Payment, Integer> {
    Optional<Payment> findByRazorpayOrderId(String orderId);
    Optional<Payment> findByRazorpayPaymentId(String paymentId);
    List<Payment> findBySubscriptionId(Integer subscriptionId);
    List<Payment> findByConsumerIdAndStatus(Integer consumerId, String status);
    List<Payment> findByConsumerIdOrderByCreatedAtDesc(Integer consumerId);
}
