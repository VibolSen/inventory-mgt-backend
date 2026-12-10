package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShipmentCheckInItemRequest {
    private Long itemId;
    private Integer receivedQuantity;
    private Integer damagedQuantity;
    private String receivedUom;
    private Boolean allowOverReceipt;
    private BigDecimal unitCost;
    private String notes;
}
