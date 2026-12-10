package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupplierAsnRequest {
    private Long shipmentId;
    private String carrierName;
    private String trackingNumber;
    private LocalDate estimatedArrivalDate;
    private Integer shippedQuantity;
    private String notes;
}
