package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CycleCountItemDTO {
    private Long id;
    private Long productId;
    private String productSku;
    private String productName;
    private Long locationId;
    private String locationCode;
    /** Masked (null) for blind counters while session is open */
    private Integer expectedQuantity;
    private Integer countedQuantity;
    private Integer recountedQuantity;
    /** Masked (null) for blind counters while session is open */
    private Integer variance;
    private boolean recountRequired;
    private boolean reconciled;
    private String notes;
}
