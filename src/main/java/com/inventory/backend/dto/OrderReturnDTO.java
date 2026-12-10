package com.inventory.backend.dto;

import com.inventory.backend.model.enums.OrderReturnStatus;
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
public class OrderReturnDTO {
    private Long id;
    private String rmaNumber;
    private String orderReference;
    private Long pickListId;
    private String reason;
    private OrderReturnStatus status;
    private String notes;
    private LocalDateTime processedAt;
    private LocalDateTime createdAt;
    @Builder.Default
    private List<OrderReturnItemDTO> items = new ArrayList<>();
}
