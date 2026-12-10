package com.inventory.backend.dto;

import com.inventory.backend.model.enums.TransferStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockTransferDTO {
    private Long id;
    private String transferNumber;
    private Long sourceLocationId;
    private String sourceLocationCode;
    private String sourceWarehouseName;
    private Long destinationLocationId;
    private String destinationLocationCode;
    private String destinationWarehouseName;
    private TransferStatus status;
    private String notes;
    private LocalDateTime dispatchedAt;
    private LocalDateTime receivedAt;
    @Builder.Default
    private List<StockTransferItemDTO> items = new ArrayList<>();
    private LocalDateTime createdAt;
}
