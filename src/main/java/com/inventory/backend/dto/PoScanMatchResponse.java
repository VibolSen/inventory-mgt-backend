package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PoScanMatchResponse {
    private boolean matched;
    private Long shipmentItemId;
    private Long productId;
    private String productSku;
    private String productName;
    private String baseUom;
    private String scannedUom;
    private int conversionFactor;
    private int scannedQuantity;
    private int convertedBaseQuantity;
    private int orderedQuantity;
    private int alreadyReceivedQuantity;
    private int remainingQuantity;
    private boolean overReceiptWarning;
    private int overReceiptQuantity;
    private String message;
}
