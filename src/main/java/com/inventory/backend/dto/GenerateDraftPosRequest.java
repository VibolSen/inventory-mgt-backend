package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GenerateDraftPosRequest {
    /** Optional subset of product IDs; if empty/null, generates POs for all eligible low-stock SKUs with a supplier */
    private List<Long> productIds;
    private String notes;
}
