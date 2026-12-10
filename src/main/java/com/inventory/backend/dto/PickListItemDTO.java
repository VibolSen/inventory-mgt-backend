package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PickListItemDTO {
    private Long id;
    private Long productId;
    private String productSku;
    private String productName;
    private String productBarcode;
    private Long locationId;
    private String locationCode;
    private Long lotId;
    private String lotNumber;
    private LocalDate lotExpiryDate;
    private Integer requestedQuantity;
    private Integer pickedQuantity;
    private boolean packedVerified;
    private Integer pickOrder;
}
