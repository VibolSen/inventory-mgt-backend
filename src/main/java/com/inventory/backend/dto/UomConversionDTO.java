package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UomConversionDTO {
    private Long id;
    private Long productId;
    private String productSku;
    private String productName;
    private String baseUom;
    private String uomName;
    private String barcode;
    private Integer conversionFactor;
    private Boolean active;
}
