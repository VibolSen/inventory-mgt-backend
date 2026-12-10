package com.inventory.backend.repository;

import com.inventory.backend.model.Shipment;
import com.inventory.backend.model.enums.ShipmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {

    Optional<Shipment> findByShipmentNumber(String shipmentNumber);

    List<Shipment> findAllByOrderByCreatedAtDesc();

    List<Shipment> findByStatusOrderByCreatedAtDesc(ShipmentStatus status);

    List<Shipment> findBySupplierIdOrderByCreatedAtDesc(Long supplierId);

    @Query("SELECT s FROM Shipment s WHERE " +
           "(:status IS NULL OR s.status = :status) AND " +
           "(:supplierId IS NULL OR s.supplier.id = :supplierId) AND " +
           "(:query IS NULL OR LOWER(s.shipmentNumber) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(s.trackingNumber) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(s.supplier.name) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY s.createdAt DESC")
    List<Shipment> searchShipments(@Param("status") ShipmentStatus status,
                                  @Param("supplierId") Long supplierId,
                                  @Param("query") String query);

    @Query("SELECT COUNT(s) FROM Shipment s WHERE s.status = 'PENDING'")
    long countPendingShipments();
}
