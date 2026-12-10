package com.inventory.backend.dto;

import com.inventory.backend.model.enums.LotStatus;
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
public class InventoryLotDTO {
    private Long id;
    private String lotNumber;
    private String batchCode;
    private Long productId;
    private String productSku;
    private String productName;
    private Long locationId;
    private String locationCode;
    private Integer quantity;
    private LocalDate manufacturedDate;
    private LocalDate expiryDate;
    private Long daysUntilExpiry;
    private LotStatus status;
    private String notes;
    private LocalDateTime createdAt;
}
