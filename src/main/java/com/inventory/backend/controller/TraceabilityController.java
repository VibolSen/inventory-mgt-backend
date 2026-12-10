package com.inventory.backend.controller;

import com.inventory.backend.dto.*;
import com.inventory.backend.model.enums.LotStatus;
import com.inventory.backend.model.enums.SerialStatus;
import com.inventory.backend.service.TraceabilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/traceability")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class TraceabilityController {

    private final TraceabilityService traceabilityService;

    @GetMapping("/lots")
    public ResponseEntity<ApiResponse<List<InventoryLotDTO>>> getLots(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) LotStatus status,
            @RequestParam(required = false) String query) {
        return ResponseEntity.ok(ApiResponse.ok(traceabilityService.filterLots(productId, locationId, status, query)));
    }

    @GetMapping("/lots/expiring")
    public ResponseEntity<ApiResponse<List<InventoryLotDTO>>> getExpiringLots(
            @RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(ApiResponse.ok(traceabilityService.getExpiringLots(days)));
    }

    @PostMapping("/lots")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<InventoryLotDTO>> createLot(@RequestBody InventoryLotRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Lot registered successfully", traceabilityService.createLot(request)));
    }

    @PutMapping("/lots/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<InventoryLotDTO>> updateLot(
            @PathVariable Long id,
            @RequestBody InventoryLotRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Lot updated", traceabilityService.updateLot(id, request)));
    }

    @GetMapping("/serials")
    public ResponseEntity<ApiResponse<List<SerialAssetDTO>>> getSerials(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) SerialStatus status,
            @RequestParam(required = false) String query) {
        return ResponseEntity.ok(ApiResponse.ok(traceabilityService.filterSerials(productId, locationId, status, query)));
    }

    @GetMapping("/serials/lookup/{serialNumber}")
    public ResponseEntity<ApiResponse<SerialAssetDTO>> lookupSerial(@PathVariable String serialNumber) {
        return ResponseEntity.ok(ApiResponse.ok(traceabilityService.lookupBySerialNumber(serialNumber)));
    }

    @PostMapping("/serials")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<SerialAssetDTO>> registerSerial(@RequestBody SerialAssetRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Serial asset registered", traceabilityService.registerSerial(request)));
    }

    @PostMapping("/serials/{id}/service-log")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<SerialAssetDTO>> addServiceLog(
            @PathVariable Long id,
            @RequestBody SerialServiceLogRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Service log recorded", traceabilityService.addServiceLog(id, request)));
    }
}
