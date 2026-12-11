package com.inventory.backend.dto;

import com.inventory.backend.model.enums.ProductStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductDTO {
    private Long id;
    private String sku;
    private String name;
    private String nameKm;
    private String description;
    private String descriptionKm;
    private String barcode;
    private BigDecimal unitPrice;
    private BigDecimal costPrice;
    private Integer stockQuantity;
    private Integer minStockLevel;
    private Integer reorderPoint;
    private Integer maxStockLevel;
    private Integer leadTimeDays;
    private String unitOfMeasure;
    private Long categoryId;
    private String categoryName;
    private Long supplierId;
    private String supplierName;
    private ProductStatus status;
    private boolean bundle;
    private boolean lowStock;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
