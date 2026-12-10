package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CycleCountCreateRequest {
    private Long warehouseId;
    private Long locationId;
    private List<Long> productIds;
    private Boolean blindMode;
    private String notes;
}
