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
public class SupplierInvoiceRequest {
    private Long shipmentId;
    private String invoiceNumber;
    private Integer invoicedQuantity;
    private BigDecimal invoicedAmount;
    private String notes;
}
