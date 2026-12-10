package com.inventory.backend.dto;

import com.inventory.backend.model.enums.LocationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryBalanceDTO {
    private Long id;
    private Long productId;
    private String productSku;
    private String productName;
    private Long warehouseId;
    private String warehouseCode;
    private String warehouseName;
    private Long locationId;
    private String locationCode;
    private LocationType locationType;
    private Integer onHandQty;
    private Integer reservedQty;
    private Integer inTransitQty;
    private Integer availableToPromiseQty;
    private LocalDateTime updatedAt;
}
