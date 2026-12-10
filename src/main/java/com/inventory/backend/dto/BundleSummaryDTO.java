package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BundleSummaryDTO {
    private Long parentProductId;
    private String parentSku;
    private String parentName;
    private Integer currentBundleStock;
    private Integer buildableQuantity;
    @Builder.Default
    private List<BomItemDTO> components = new ArrayList<>();
}
