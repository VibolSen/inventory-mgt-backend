package com.inventory.backend.dto;

import com.inventory.backend.model.enums.RtvStatus;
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
public class ReturnToVendorDTO {
    private Long id;
    private String rtvNumber;
    private Long shipmentId;
    private String shipmentNumber;
    private Long supplierId;
    private String supplierName;
    private Long productId;
    private String productSku;
    private String productName;
    private Long quarantineLocationId;
    private String quarantineLocationCode;
    private Integer quantity;
    private BigDecimal unitCost;
    private BigDecimal totalValue;
    private RtvStatus status;
    private String reason;
    private String vendorRmaNumber;
    private BigDecimal creditAmount;
    private String notes;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
}
