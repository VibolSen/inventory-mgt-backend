package com.inventory.backend.repository;

import com.inventory.backend.model.ProductUomConversion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductUomConversionRepository extends JpaRepository<ProductUomConversion, Long> {
    List<ProductUomConversion> findByActiveTrueOrderByProductIdAscConversionFactorAsc();
    List<ProductUomConversion> findByProductIdAndActiveTrueOrderByConversionFactorAsc(Long productId);
    Optional<ProductUomConversion> findByProductIdAndUomNameIgnoreCase(Long productId, String uomName);
    Optional<ProductUomConversion> findByBarcodeIgnoreCase(String barcode);
    boolean existsByProductIdAndUomNameIgnoreCase(Long productId, String uomName);
    boolean existsByBarcodeIgnoreCase(String barcode);
}
