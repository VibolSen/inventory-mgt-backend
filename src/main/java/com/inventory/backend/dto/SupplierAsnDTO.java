package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupplierAsnDTO {
    private Long id;
    private String asnNumber;
    private Long shipmentId;
    private String shipmentNumber;
    private Long supplierId;
    private String supplierName;
    private String carrierName;
    private String trackingNumber;
    private LocalDate estimatedArrivalDate;
    private Integer shippedQuantity;
    private String notes;
    private LocalDateTime createdAt;
}
