package com.inventory.backend.repository;

import com.inventory.backend.model.StockTransfer;
import com.inventory.backend.model.enums.TransferStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockTransferRepository extends JpaRepository<StockTransfer, Long> {
    List<StockTransfer> findAllByOrderByCreatedAtDesc();
    List<StockTransfer> findByStatusOrderByCreatedAtDesc(TransferStatus status);
}
