package com.inventory.backend.dto;

import com.inventory.backend.model.enums.AdjustmentReasonCode;
import com.inventory.backend.model.enums.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockAdjustmentRequest {
    private Long productId;
    private Integer newQuantity; // or adjustment offset
    private Integer quantityChange; // +10 or -5
    private TransactionType type; // ADJUSTMENT, DAMAGE, RETURN
    private AdjustmentReasonCode reasonCode;
    private Long userId;
    private String deviceId;
    private String notes;
}
