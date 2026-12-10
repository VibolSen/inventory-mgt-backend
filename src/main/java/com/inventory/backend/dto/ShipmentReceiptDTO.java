package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShipmentReceiptDTO {
    private Long id;
    private Long shipmentItemId;
    private Long productId;
    private String productName;
    private String productSku;
    private Integer receivedQuantity;
    private Integer damagedQuantity;
    private BigDecimal unitCost;
    private String notes;
    private LocalDateTime receivedAt;
}
