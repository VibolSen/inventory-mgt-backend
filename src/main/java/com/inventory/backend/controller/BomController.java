package com.inventory.backend.controller;

import com.inventory.backend.dto.ApiResponse;
import com.inventory.backend.dto.BomItemRequest;
import com.inventory.backend.dto.BundleSummaryDTO;
import com.inventory.backend.dto.KitOperationRequest;
import com.inventory.backend.service.BomService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bom")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class BomController {

    private final BomService bomService;

    @GetMapping("/bundles")
    public ResponseEntity<ApiResponse<List<BundleSummaryDTO>>> getAllBundles() {
        return ResponseEntity.ok(ApiResponse.ok(bomService.getAllBundles()));
    }

    @GetMapping("/{parentProductId}")
    public ResponseEntity<ApiResponse<BundleSummaryDTO>> getBundleBom(@PathVariable Long parentProductId) {
        return ResponseEntity.ok(ApiResponse.ok(bomService.getBundleBom(parentProductId)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<BundleSummaryDTO>> upsertBomItem(@RequestBody BomItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("BOM component saved", bomService.upsertBomItem(request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Void>> deleteBomItem(@PathVariable Long id) {
        bomService.deleteBomItem(id);
        return ResponseEntity.ok(ApiResponse.ok("BOM component removed", null));
    }

    @PostMapping("/{parentProductId}/assemble")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<BundleSummaryDTO>> assembleBundle(
            @PathVariable Long parentProductId,
            @RequestBody KitOperationRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Kit assembled and component stock deducted",
                bomService.assembleBundle(parentProductId, request)));
    }

    @PostMapping("/{parentProductId}/disassemble")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<BundleSummaryDTO>> disassembleBundle(
            @PathVariable Long parentProductId,
            @RequestBody KitOperationRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Kit disassembled and component stock restored",
                bomService.disassembleBundle(parentProductId, request)));
    }
}
