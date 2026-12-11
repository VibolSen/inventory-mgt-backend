package com.inventory.backend.repository;

import com.inventory.backend.model.WebhookSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WebhookSubscriptionRepository extends JpaRepository<WebhookSubscription, Long> {
    List<WebhookSubscription> findAllByOrderByCreatedAtDesc();
    List<WebhookSubscription> findByEventTypeAndActiveTrue(String eventType);
}
