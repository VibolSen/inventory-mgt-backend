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
public class OrderReturnProcessRequest {
    private List<DispositionDecision> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DispositionDecision {
        private Long itemId;
        private ReturnDisposition disposition;
        private Long targetLocationId;
        private String inspectionNotes;
    }
}
