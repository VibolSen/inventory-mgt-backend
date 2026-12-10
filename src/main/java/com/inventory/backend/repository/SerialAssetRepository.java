package com.inventory.backend.repository;

import com.inventory.backend.model.SerialAsset;
import com.inventory.backend.model.enums.SerialStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SerialAssetRepository extends JpaRepository<SerialAsset, Long> {

    Optional<SerialAsset> findBySerialNumberIgnoreCase(String serialNumber);

    boolean existsBySerialNumberIgnoreCase(String serialNumber);

    @Query("SELECT s FROM SerialAsset s WHERE " +
           "(:productId IS NULL OR s.product.id = :productId) AND " +
           "(:locationId IS NULL OR s.location.id = :locationId) AND " +
           "(:status IS NULL OR s.status = :status) AND " +
           "(:query IS NULL OR LOWER(s.serialNumber) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(s.product.name) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(s.product.sku) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY s.createdAt DESC")
    List<SerialAsset> filterSerials(@Param("productId") Long productId,
                                    @Param("locationId") Long locationId,
                                    @Param("status") SerialStatus status,
                                    @Param("query") String query);
}
