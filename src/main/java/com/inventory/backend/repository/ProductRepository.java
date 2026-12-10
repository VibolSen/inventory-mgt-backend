package com.inventory.backend.repository;

import com.inventory.backend.model.Product;
import com.inventory.backend.model.enums.ProductStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    // Efficient category-based lookup in single unified product table
    List<Product> findByCategoryId(Long categoryId);

    List<Product> findByCategoryIdAndStatus(Long categoryId, ProductStatus status);

    List<Product> findBySupplierId(Long supplierId);

    Optional<Product> findBySku(String sku);

    Optional<Product> findBySkuIgnoreCase(String sku);

    Optional<Product> findByBarcode(String barcode);

    boolean existsBySkuIgnoreCase(String sku);

    boolean existsByBarcode(String barcode);

    // Low stock detection
    @Query("SELECT p FROM Product p WHERE p.stockQuantity <= p.minStockLevel AND p.status = 'ACTIVE'")
    List<Product> findLowStockProducts();

    // Unified search query across name, SKU, barcode, category name
    @Query("SELECT p FROM Product p WHERE " +
           "(:categoryId IS NULL OR p.category.id = :categoryId) AND " +
           "(:status IS NULL OR p.status = :status) AND " +
           "(:query IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(p.sku) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(p.barcode) LIKE LOWER(CONCAT('%', :query, '%')))")
    List<Product> searchProducts(@Param("categoryId") Long categoryId,
                                 @Param("status") ProductStatus status,
                                 @Param("query") String query);

    @Query("SELECT COUNT(p) FROM Product p WHERE p.stockQuantity <= p.minStockLevel AND p.status = 'ACTIVE'")
    long countLowStockProducts();

    List<Product> findByBundleTrueOrderByNameAsc();
}
