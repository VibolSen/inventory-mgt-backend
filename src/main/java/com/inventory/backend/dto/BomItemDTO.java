package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BomItemDTO {
    private Long id;
    private Long parentProductId;
    private Long componentProductId;
    private String componentSku;
    private String componentName;
    private Integer quantityRequired;
    private Integer componentAvailableStock;
    private Integer maxKitsFromComponent;
    private String notes;
}
