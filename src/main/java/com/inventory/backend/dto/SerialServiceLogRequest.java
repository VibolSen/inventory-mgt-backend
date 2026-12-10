package com.inventory.backend.dto;

import com.inventory.backend.model.enums.SerialStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SerialServiceLogRequest {
    private String entry;
    private SerialStatus newStatus;
    private Long newLocationId;
}
