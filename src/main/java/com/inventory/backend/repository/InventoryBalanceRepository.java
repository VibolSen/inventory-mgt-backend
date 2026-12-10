package com.inventory.backend.repository;

import com.inventory.backend.model.InventoryBalance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InventoryBalanceRepository extends JpaRepository<InventoryBalance, Long> {

    Optional<InventoryBalance> findByProductIdAndLocationId(Long productId, Long locationId);

    List<InventoryBalance> findByProductId(Long productId);

    List<InventoryBalance> findByLocationId(Long locationId);

    @Query("SELECT b FROM InventoryBalance b WHERE " +
           "(:warehouseId IS NULL OR b.location.warehouse.id = :warehouseId) AND " +
           "(:locationId IS NULL OR b.location.id = :locationId) AND " +
           "(:productId IS NULL OR b.product.id = :productId) " +
           "ORDER BY b.location.warehouse.code ASC, b.location.code ASC, b.product.sku ASC")
    List<InventoryBalance> filterBalances(@Param("warehouseId") Long warehouseId,
                                          @Param("locationId") Long locationId,
                                          @Param("productId") Long productId);
}
