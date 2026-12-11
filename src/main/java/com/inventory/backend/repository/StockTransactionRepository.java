package com.inventory.backend.repository;

import com.inventory.backend.model.StockTransaction;
import com.inventory.backend.model.enums.ApprovalStatus;
import com.inventory.backend.model.enums.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface StockTransactionRepository extends JpaRepository<StockTransaction, Long> {

    List<StockTransaction> findByProductIdOrderByCreatedAtDesc(Long productId);

    List<StockTransaction> findByTypeOrderByCreatedAtDesc(TransactionType type);

    List<StockTransaction> findAllByOrderByCreatedAtDesc();

    Page<StockTransaction> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<StockTransaction> findByApprovalStatusOrderByCreatedAtDesc(ApprovalStatus approvalStatus);

    @Query("SELECT t FROM StockTransaction t WHERE " +
           "(:productId IS NULL OR t.product.id = :productId) AND " +
           "(:type IS NULL OR t.type = :type) AND " +
           "(:startDate IS NULL OR t.createdAt >= :startDate) AND " +
           "(:endDate IS NULL OR t.createdAt <= :endDate) " +
           "ORDER BY t.createdAt DESC")
    List<StockTransaction> filterTransactions(@Param("productId") Long productId,
                                              @Param("type") TransactionType type,
                                              @Param("startDate") LocalDateTime startDate,
                                              @Param("endDate") LocalDateTime endDate);
}
