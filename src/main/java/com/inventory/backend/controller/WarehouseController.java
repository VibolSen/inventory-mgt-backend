package com.inventory.backend.controller;

import com.inventory.backend.dto.*;
import com.inventory.backend.service.WarehouseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/warehouses")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class WarehouseController {

    private final WarehouseService warehouseService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<WarehouseDTO>>> getWarehouses() {
        return ResponseEntity.ok(ApiResponse.ok(warehouseService.getAllWarehouses()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<WarehouseDTO>> getWarehouseById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(warehouseService.getWarehouseById(id)));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<WarehouseDTO>> createWarehouse(@RequestBody WarehouseRequest request) {
        WarehouseDTO created = warehouseService.createWarehouse(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Warehouse created successfully", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<WarehouseDTO>> updateWarehouse(
            @PathVariable Long id,
            @RequestBody WarehouseRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Warehouse updated", warehouseService.updateWarehouse(id, request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deactivateWarehouse(@PathVariable Long id) {
        warehouseService.deactivateWarehouse(id);
        return ResponseEntity.ok(ApiResponse.ok("Warehouse deactivated", null));
    }

    @GetMapping("/locations")
    public ResponseEntity<ApiResponse<List<StorageLocationDTO>>> getAllLocations() {
        return ResponseEntity.ok(ApiResponse.ok(warehouseService.getAllLocations()));
    }

    @GetMapping("/{warehouseId}/locations")
    public ResponseEntity<ApiResponse<List<StorageLocationDTO>>> getLocationsByWarehouse(@PathVariable Long warehouseId) {
        return ResponseEntity.ok(ApiResponse.ok(warehouseService.getLocationsByWarehouse(warehouseId)));
    }

    @GetMapping("/locations/barcode/{code}")
    public ResponseEntity<ApiResponse<StorageLocationDTO>> getLocationByCode(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.ok(warehouseService.getLocationByCode(code)));
    }

    @GetMapping("/locations/suggest-putaway")
    public ResponseEntity<ApiResponse<List<StorageLocationDTO>>> suggestPutaway(
            @RequestParam(required = false) Long productId,
            @RequestParam(defaultValue = "1") int qty) {
        return ResponseEntity.ok(ApiResponse.ok(warehouseService.suggestPutawayLocations(productId, qty)));
    }

    @PostMapping("/locations")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<StorageLocationDTO>> createLocation(@RequestBody StorageLocationRequest request) {
        StorageLocationDTO created = warehouseService.createLocation(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Storage location created successfully", created));
    }

    @PutMapping("/locations/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<StorageLocationDTO>> updateLocation(
            @PathVariable Long id,
            @RequestBody StorageLocationRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Storage location updated", warehouseService.updateLocation(id, request)));
    }

    @DeleteMapping("/locations/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deactivateLocation(@PathVariable Long id) {
        warehouseService.deactivateLocation(id);
        return ResponseEntity.ok(ApiResponse.ok("Storage location deactivated", null));
    }

    @GetMapping("/balances")
    public ResponseEntity<ApiResponse<List<InventoryBalanceDTO>>> getBalances(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(warehouseService.getBalances(warehouseId, locationId, productId)));
    }

    @PostMapping("/balances")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<InventoryBalanceDTO>> upsertBalance(@RequestBody InventoryBalanceRequest request) {
        InventoryBalanceDTO saved = warehouseService.upsertBalance(request);
        return ResponseEntity.ok(ApiResponse.ok("Inventory balance updated", saved));
    }
}
