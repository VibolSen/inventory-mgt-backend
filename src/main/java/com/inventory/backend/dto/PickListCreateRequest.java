package com.inventory.backend.dto;

import com.inventory.backend.model.enums.PickStrategy;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PickListCreateRequest {
    private PickStrategy strategy;
    /** FEFO (First-Expired, First-Out) or FIFO (First-In, First-Out) */
    private String routingPolicy;
    private String orderReferences;
    private String notes;
    private List<PickLineRequest> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PickLineRequest {
        private Long productId;
        private Integer requestedQuantity;
    }
}
