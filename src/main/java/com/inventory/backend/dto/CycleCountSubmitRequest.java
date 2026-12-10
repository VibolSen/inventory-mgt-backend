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
public class CycleCountSubmitRequest {
    private List<ItemCountEntry> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ItemCountEntry {
        private Long itemId;
        private Integer countedQuantity;
        private String notes;
    }
}
