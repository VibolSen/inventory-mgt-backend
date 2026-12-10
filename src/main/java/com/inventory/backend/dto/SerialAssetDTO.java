package com.inventory.backend.dto;

import com.inventory.backend.model.enums.SerialStatus;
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
public class SerialAssetDTO {
    private Long id;
    private String serialNumber;
    private Long productId;
    private String productSku;
    private String productName;
    private Long locationId;
    private String locationCode;
    private SerialStatus status;
    private LocalDate warrantyStartDate;
    private LocalDate warrantyExpiryDate;
    private boolean underWarranty;
    private LocalDate lastInspectionDate;
    private String serviceHistory;
    private String notes;
    private LocalDateTime createdAt;
}
