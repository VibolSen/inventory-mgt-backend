package com.inventory.backend.dto;

import com.inventory.backend.model.enums.CycleCountStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CycleCountSessionDTO {
    private Long id;
    private String sessionNumber;
    private Long warehouseId;
    private String warehouseName;
    private Long locationId;
    private String locationCode;
    private CycleCountStatus status;
    private boolean blindMode;
    private String notes;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    @Builder.Default
    private List<CycleCountItemDTO> items = new ArrayList<>();
}
