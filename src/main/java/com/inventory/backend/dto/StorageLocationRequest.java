package com.inventory.backend.dto;

import com.inventory.backend.model.enums.LocationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StorageLocationRequest {
    private Long warehouseId;
    private String code;
    private String zone;
    private String aisle;
    private String shelf;
    private String bin;
    private LocationType type;
    private Integer maxCapacity;
    private Boolean active;
}
