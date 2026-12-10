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
public class ReturnToVendorRequest {
    private Long shipmentId;
    private Long supplierId;
    private Long productId;
    private Long quarantineLocationId;
    private Integer quantity;
    private BigDecimal unitCost;
    private String reason;
    private String notes;
}
