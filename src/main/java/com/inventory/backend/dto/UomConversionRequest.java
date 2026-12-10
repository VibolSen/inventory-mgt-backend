package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UomConversionRequest {
    private Long productId;
    private String uomName;
    private String barcode;
    private Integer conversionFactor;
}
