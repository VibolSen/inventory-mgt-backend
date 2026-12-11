package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WarehouseDTO {
    private Long id;
    private String code;
    private String name;
    private String nameKm;
    private String address;
    private String addressKm;
    private String phone;
    private Boolean active;
    private long locationCount;
    private LocalDateTime createdAt;
}
