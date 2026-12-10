package com.inventory.backend.dto;

import com.inventory.backend.model.enums.LotStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryLotRequest {
    private String lotNumber;
    private String batchCode;
    private Long productId;
    private Long locationId;
    private Integer quantity;
    private LocalDate manufacturedDate;
    private LocalDate expiryDate;
    private LotStatus status;
    private String notes;
}
