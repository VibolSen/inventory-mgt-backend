package com.inventory.backend.controller;

import com.inventory.backend.dto.*;
import com.inventory.backend.model.enums.ShipmentStatus;
import com.inventory.backend.service.ShipmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/shipments")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ShipmentController {

    private final ShipmentService shipmentService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ShipmentDTO>>> getShipments(
            @RequestParam(required = false) ShipmentStatus status,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) String query) {
        List<ShipmentDTO> list = shipmentService.searchShipments(status, supplierId, query);
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ShipmentDTO>> getShipmentById(@PathVariable Long id) {
        ShipmentDTO dto = shipmentService.getShipmentById(id);
        return ResponseEntity.ok(ApiResponse.ok(dto));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<ShipmentDTO>> createShipment(@RequestBody ShipmentCreateRequest request) {
        ShipmentDTO created = shipmentService.createShipment(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Shipment purchase order created successfully", created));
    }

    @PostMapping("/{id}/check-in")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<ShipmentDTO>> checkInDelivery(
            @PathVariable Long id,
            @RequestBody ShipmentCheckInRequest request) {
        ShipmentDTO updated = shipmentService.checkInDelivery(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Shipment delivery checked in and stock updated successfully", updated));
    }

    @PostMapping("/{id}/scan-match")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<PoScanMatchResponse>> scanMatchBarcode(
            @PathVariable Long id,
            @RequestBody PoScanMatchRequest request) {
        PoScanMatchResponse result = shipmentService.matchScannedBarcode(id, request);
        return ResponseEntity.ok(ApiResponse.ok(result.getMessage(), result));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ShipmentDTO>> cancelShipment(@PathVariable Long id) {
        ShipmentDTO cancelled = shipmentService.cancelShipment(id);
        return ResponseEntity.ok(ApiResponse.ok("Shipment cancelled successfully", cancelled));
    }
}
