package com.inventory.backend.controller;

import com.inventory.backend.dto.*;
import com.inventory.backend.service.ReorderingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reordering")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ReorderingController {

    private final ReorderingService reorderingService;

    @GetMapping("/suggestions")
    public ResponseEntity<ApiResponse<List<ReorderSuggestionDTO>>> getSuggestions() {
        return ResponseEntity.ok(ApiResponse.ok(reorderingService.getReorderSuggestions()));
    }

    @PatchMapping("/products/{productId}/thresholds")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ProductDTO>> updateThresholds(
            @PathVariable Long productId,
            @RequestBody ReorderThresholdRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Replenishment thresholds updated",
                reorderingService.updateThresholds(productId, request)));
    }

    @PostMapping("/generate-draft-pos")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<List<ShipmentDTO>>> generateDraftPos(
            @RequestBody(required = false) GenerateDraftPosRequest request) {
        List<ShipmentDTO> pos = reorderingService.generateConsolidatedDraftPos(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Generated " + pos.size() + " consolidated PO(s)", pos));
    }
}
