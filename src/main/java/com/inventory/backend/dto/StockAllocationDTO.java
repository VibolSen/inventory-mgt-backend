package com.inventory.backend.dto;

import com.inventory.backend.model.enums.AllocationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockAllocationDTO {
    private Long id;
    private String allocationNumber;
    private String orderReference;
    private Long productId;
    private String productSku;
    private String productName;
    private Long locationId;
    private String locationCode;
    private String warehouseName;
    private Integer quantity;
    private AllocationStatus status;
    private String notes;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
}
