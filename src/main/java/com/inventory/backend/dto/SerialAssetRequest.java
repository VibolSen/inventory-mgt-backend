package com.inventory.backend.dto;

import com.inventory.backend.model.enums.SerialStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SerialAssetRequest {
    private String serialNumber;
    private Long productId;
    private Long locationId;
    private SerialStatus status;
    private LocalDate warrantyStartDate;
    private LocalDate warrantyExpiryDate;
    private String notes;
}
