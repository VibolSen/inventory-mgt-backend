package com.inventory.backend.repository;

import com.inventory.backend.model.CycleCountSession;
import com.inventory.backend.model.enums.CycleCountStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CycleCountSessionRepository extends JpaRepository<CycleCountSession, Long> {
    List<CycleCountSession> findAllByOrderByCreatedAtDesc();
    List<CycleCountSession> findByStatusOrderByCreatedAtDesc(CycleCountStatus status);
}
