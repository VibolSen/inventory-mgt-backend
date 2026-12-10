package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShipmentCreateRequest {
    private Long supplierId;
    private String trackingNumber;
    private LocalDate expectedDate;
    private String notes;
    @Builder.Default
    private List<ShipmentItemRequest> items = new ArrayList<>();
}
