package com.inventory.backend.dto;

import com.inventory.backend.model.enums.ProductStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductRequest {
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
    private Long supplierId;
    private ProductStatus status;
    private Boolean bundle;
}
