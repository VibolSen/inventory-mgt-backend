package com.inventory.backend.repository;

import com.inventory.backend.model.Notification;
import com.inventory.backend.model.enums.NotificationCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findAllByOrderByCreatedAtDesc();
    List<Notification> findByReadFlagFalseOrderByCreatedAtDesc();
    long countByReadFlagFalse();
    boolean existsByCategoryAndReferenceIdAndReadFlagFalse(NotificationCategory category, String referenceId);
}
