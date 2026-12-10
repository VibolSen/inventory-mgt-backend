package com.inventory.backend.repository;

import com.inventory.backend.model.ReturnToVendor;
import com.inventory.backend.model.enums.RtvStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReturnToVendorRepository extends JpaRepository<ReturnToVendor, Long> {

    Optional<ReturnToVendor> findByRtvNumberIgnoreCase(String rtvNumber);

    @Query("SELECT r FROM ReturnToVendor r WHERE " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:supplierId IS NULL OR r.supplier.id = :supplierId) AND " +
           "(:productId IS NULL OR r.product.id = :productId) AND " +
           "(:query IS NULL OR LOWER(r.rtvNumber) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(r.product.name) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(r.supplier.name) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY r.createdAt DESC")
    List<ReturnToVendor> filterRtvs(@Param("status") RtvStatus status,
                                    @Param("supplierId") Long supplierId,
                                    @Param("productId") Long productId,
                                    @Param("query") String query);
}
