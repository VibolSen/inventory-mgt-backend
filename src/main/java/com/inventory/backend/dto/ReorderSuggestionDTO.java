package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReorderSuggestionDTO {
    private Long productId;
    private String productSku;
    private String productName;
    private Long supplierId;
    private String supplierName;
    private Integer currentStock;
    private Integer effectiveReorderPoint;
    private Integer targetMaxStock;
    private Integer leadTimeDays;
    private Integer suggestedOrderQuantity;
    private BigDecimal unitCost;
    private BigDecimal estimatedOrderCost;
}
