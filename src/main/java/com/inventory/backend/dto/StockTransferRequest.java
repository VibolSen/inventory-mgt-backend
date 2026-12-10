package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockTransferRequest {
    private Long sourceLocationId;
    private Long destinationLocationId;
    private String notes;
    private List<StockTransferItemRequest> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class StockTransferItemRequest {
        private Long productId;
        private Integer quantity;
    }
}
