package com.inventory.backend.dto;

import com.inventory.backend.model.enums.ShipmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShipmentDTO {
    private Long id;
    private String shipmentNumber;
    private Long supplierId;
    private String supplierName;
    private String trackingNumber;
    private Long userId;
    private String userName;
    private ShipmentStatus status;
    private BigDecimal totalCost;
    private LocalDate expectedDate;
    private LocalDateTime receivedDate;
    private String notes;
    private int totalOrderedQuantity;
    private int totalReceivedQuantity;
    private int totalDamagedQuantity;
    private int totalRemainingQuantity;
    @Builder.Default
    private List<ShipmentItemDTO> items = new ArrayList<>();
    @Builder.Default
    private List<ShipmentReceiptDTO> receipts = new ArrayList<>();
    private LocalDateTime createdAt;
}
