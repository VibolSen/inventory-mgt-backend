package com.inventory.backend.dto;

import com.inventory.backend.model.enums.PickListStatus;
import com.inventory.backend.model.enums.PickStrategy;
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
public class PickListDTO {
    private Long id;
    private String pickListNumber;
    private PickStrategy strategy;
    private String routingPolicy;
    private String orderReferences;
    private PickListStatus status;
    private String carrierName;
    private String trackingNumber;
    private String shippingLabelRef;
    private String notes;
    private LocalDateTime pickedAt;
    private LocalDateTime packedAt;
    private LocalDateTime shippedAt;
    private LocalDateTime createdAt;
    @Builder.Default
    private List<PickListItemDTO> items = new ArrayList<>();
}
