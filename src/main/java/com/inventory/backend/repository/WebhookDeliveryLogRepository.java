package com.inventory.backend.repository;

import com.inventory.backend.model.WebhookDeliveryLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WebhookDeliveryLogRepository extends JpaRepository<WebhookDeliveryLog, Long> {
    List<WebhookDeliveryLog> findTop50ByOrderByDeliveredAtDesc();
}
