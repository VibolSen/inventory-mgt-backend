package com.inventory.backend.controller;

import com.inventory.backend.dto.*;
import com.inventory.backend.model.enums.AllocationStatus;
import com.inventory.backend.model.enums.TransferStatus;
import com.inventory.backend.service.TransferAllocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class TransferAllocationController {

    private final TransferAllocationService service;

    @GetMapping("/transfers")
    public ResponseEntity<ApiResponse<List<StockTransferDTO>>> getTransfers(
            @RequestParam(required = false) TransferStatus status) {
        return ResponseEntity.ok(ApiResponse.ok(service.getTransfers(status)));
    }

    @PostMapping("/transfers")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<StockTransferDTO>> createTransfer(@RequestBody StockTransferRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Transfer created in DRAFT", service.createTransfer(request)));
    }

    @PostMapping("/transfers/{id}/dispatch")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<StockTransferDTO>> dispatchTransfer(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Transfer dispatched (IN_TRANSIT)", service.dispatchTransfer(id)));
    }

    @PostMapping("/transfers/{id}/receive")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<StockTransferDTO>> receiveTransfer(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Transfer received at destination", service.receiveTransfer(id)));
    }

    @PostMapping("/transfers/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<StockTransferDTO>> cancelTransfer(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Transfer cancelled", service.cancelTransfer(id)));
    }

    @GetMapping("/allocations")
    public ResponseEntity<ApiResponse<List<StockAllocationDTO>>> getAllocations(
            @RequestParam(required = false) AllocationStatus status,
            @RequestParam(required = false) Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(service.getAllocations(status, productId)));
    }

    @PostMapping("/allocations")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<StockAllocationDTO>> createAllocation(@RequestBody StockAllocationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Stock reserved for order", service.createAllocation(request)));
    }

    @PostMapping("/allocations/{id}/fulfill")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<StockAllocationDTO>> fulfillAllocation(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Allocation fulfilled and stock deducted", service.fulfillAllocation(id)));
    }

    @PostMapping("/allocations/{id}/release")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<StockAllocationDTO>> releaseAllocation(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Allocation released back to available stock", service.releaseAllocation(id)));
    }
}
