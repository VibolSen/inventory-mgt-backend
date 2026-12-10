package com.inventory.backend.dto;

import com.inventory.backend.model.enums.ThreeWayMatchStatus;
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
public class SupplierInvoiceDTO {
    private Long id;
    private String invoiceNumber;
    private Long shipmentId;
    private String shipmentNumber;
    private Long supplierId;
    private String supplierName;
    private Integer invoicedQuantity;
    private BigDecimal invoicedAmount;
    private BigDecimal poExpectedAmount;
    private Integer receivedQuantitySnapshot;
    private ThreeWayMatchStatus matchStatus;
    private String notes;
    private LocalDateTime approvedAt;
    private LocalDateTime createdAt;
}
