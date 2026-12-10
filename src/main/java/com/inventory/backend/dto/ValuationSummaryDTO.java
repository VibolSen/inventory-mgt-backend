package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ValuationSummaryDTO {
    private BigDecimal totalFifoValue;
    private BigDecimal totalWacValue;
    private BigDecimal totalRetailValue;
    private BigDecimal unrealizedGrossMargin;
    private Integer totalUnitsOnHand;
    @Builder.Default
    private List<SkuValuationDTO> items = new ArrayList<>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SkuValuationDTO {
        private Long productId;
        private String sku;
        private String name;
        private Integer onHandQty;
        private BigDecimal wacUnitCost;
        private BigDecimal wacTotalValue;
        private BigDecimal fifoTotalValue;
        private BigDecimal retailTotalValue;
    }
}
