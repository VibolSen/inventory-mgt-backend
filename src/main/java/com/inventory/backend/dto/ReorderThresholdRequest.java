package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReorderThresholdRequest {
    private Integer reorderPoint;
    private Integer maxStockLevel;
    private Integer leadTimeDays;
}
