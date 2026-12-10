package com.inventory.backend.dto;

import com.inventory.backend.model.enums.ReturnDisposition;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderReturnCreateRequest {
    private String orderReference;
    private Long pickListId;
    private String reason;
    private String notes;
    private List<ReturnLineRequest> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ReturnLineRequest {
        private Long productId;
        private Integer quantity;
        private ReturnDisposition disposition;
        private Long targetLocationId;
        private String inspectionNotes;
    }
}
