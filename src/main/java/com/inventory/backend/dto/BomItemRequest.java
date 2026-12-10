package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BomItemRequest {
    private Long parentProductId;
    private Long componentProductId;
    private Integer quantityRequired;
    private String notes;
}
