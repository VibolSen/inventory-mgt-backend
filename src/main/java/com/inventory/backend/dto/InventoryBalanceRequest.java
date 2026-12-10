package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryBalanceRequest {
    private Long productId;
    private Long locationId;
    private Integer onHandQty;
    private Integer reservedQty;
    private Integer inTransitQty;
}
