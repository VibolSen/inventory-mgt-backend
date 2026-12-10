package com.inventory.backend.repository;

import com.inventory.backend.model.OrderReturn;
import com.inventory.backend.model.enums.OrderReturnStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderReturnRepository extends JpaRepository<OrderReturn, Long> {
    List<OrderReturn> findAllByOrderByCreatedAtDesc();
    List<OrderReturn> findByStatusOrderByCreatedAtDesc(OrderReturnStatus status);
}
