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
public class PickConfirmRequest {
    private List<PickedItemEntry> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PickedItemEntry {
        private Long itemId;
        private Integer pickedQuantity;
    }
}
