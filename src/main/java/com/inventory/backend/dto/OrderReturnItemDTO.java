package com.inventory.backend.dto;

import com.inventory.backend.model.enums.ReturnDisposition;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderReturnItemDTO {
    private Long id;
    private Long productId;
    private String productSku;
    private String productName;
    private Integer quantity;
    private ReturnDisposition disposition;
    private Long targetLocationId;
    private String targetLocationCode;
    private String inspectionNotes;
}
