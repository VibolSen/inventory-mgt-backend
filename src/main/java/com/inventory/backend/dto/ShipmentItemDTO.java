package com.inventory.backend.dto;

import com.inventory.backend.model.enums.ShipmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShipmentItemDTO {
    private Long id;
    private Long productId;
    private String productName;
    private String productSku;
    private Integer orderedQuantity;
    private Integer receivedQuantity;
    private Integer damagedQuantity;
    private Integer remainingQuantity;
    private BigDecimal unitCost;
    private ShipmentStatus itemStatus;
    private String notes;
}
