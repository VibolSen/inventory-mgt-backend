package com.inventory.backend.repository;

import com.inventory.backend.model.ShipmentReceipt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShipmentReceiptRepository extends JpaRepository<ShipmentReceipt, Long> {
    List<ShipmentReceipt> findByShipmentIdOrderByReceivedAtDesc(Long shipmentId);
}
