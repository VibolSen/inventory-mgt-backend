package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockTransferItemDTO {
    private Long id;
    private Long productId;
    private String productSku;
    private String productName;
    private Integer quantity;
    private Integer receivedQuantity;
}
