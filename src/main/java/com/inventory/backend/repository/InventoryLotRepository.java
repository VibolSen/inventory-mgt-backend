package com.inventory.backend.repository;

import com.inventory.backend.model.InventoryLot;
import com.inventory.backend.model.enums.LotStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface InventoryLotRepository extends JpaRepository<InventoryLot, Long> {

    Optional<InventoryLot> findByLotNumberIgnoreCase(String lotNumber);

    boolean existsByLotNumberIgnoreCase(String lotNumber);

    List<InventoryLot> findByProductIdOrderByExpiryDateAsc(Long productId);

    @Query("SELECT l FROM InventoryLot l WHERE l.expiryDate IS NOT NULL AND l.expiryDate <= :cutoff " +
           "AND l.quantity > 0 ORDER BY l.expiryDate ASC")
    List<InventoryLot> findExpiringOnOrBefore(@Param("cutoff") LocalDate cutoff);

    @Query("SELECT l FROM InventoryLot l WHERE " +
           "(:productId IS NULL OR l.product.id = :productId) AND " +
           "(:locationId IS NULL OR l.location.id = :locationId) AND " +
           "(:status IS NULL OR l.status = :status) AND " +
           "(:query IS NULL OR LOWER(l.lotNumber) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(l.batchCode) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(l.product.name) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY l.expiryDate ASC, l.createdAt DESC")
    List<InventoryLot> filterLots(@Param("productId") Long productId,
                                  @Param("locationId") Long locationId,
                                  @Param("status") LotStatus status,
                                  @Param("query") String query);
}
