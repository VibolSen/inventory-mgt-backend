package com.inventory.backend.repository;

import com.inventory.backend.model.StockAllocation;
import com.inventory.backend.model.enums.AllocationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StockAllocationRepository extends JpaRepository<StockAllocation, Long> {

    @Query("SELECT a FROM StockAllocation a WHERE " +
           "(:status IS NULL OR a.status = :status) AND " +
           "(:productId IS NULL OR a.product.id = :productId) " +
           "ORDER BY a.createdAt DESC")
    List<StockAllocation> filterAllocations(@Param("status") AllocationStatus status,
                                            @Param("productId") Long productId);
}
