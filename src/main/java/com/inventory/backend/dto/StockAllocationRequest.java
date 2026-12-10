package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockAllocationRequest {
    private String orderReference;
    private Long productId;
    private Long locationId;
    private Integer quantity;
    private String notes;
}
