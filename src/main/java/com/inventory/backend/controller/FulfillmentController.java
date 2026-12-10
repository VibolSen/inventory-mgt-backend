package com.inventory.backend.controller;

import com.inventory.backend.dto.*;
import com.inventory.backend.model.enums.PickListStatus;
import com.inventory.backend.service.FulfillmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fulfillment/pick-lists")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class FulfillmentController {

    private final FulfillmentService fulfillmentService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<PickListDTO>>> getPickLists(
            @RequestParam(required = false) PickListStatus status) {
        return ResponseEntity.ok(ApiResponse.ok(fulfillmentService.getPickLists(status)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<PickListDTO>> createPickList(@RequestBody PickListCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Pick list generated", fulfillmentService.createPickList(request)));
    }

    @PostMapping("/{id}/pick")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<PickListDTO>> confirmPicks(
            @PathVariable Long id,
            @RequestBody PickConfirmRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Pick quantities confirmed",
                fulfillmentService.confirmPicks(id, request)));
    }

    @PostMapping("/{id}/pack-verify")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<PickListDTO>> verifyPackScan(
            @PathVariable Long id,
            @RequestBody PackVerifyRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Pack barcode verified",
                fulfillmentService.verifyPackScan(id, request)));
    }

    @PostMapping("/{id}/ship")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<PickListDTO>> shipPickList(
            @PathVariable Long id,
            @RequestBody(required = false) ShipPickListRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Pick list shipped and stock deducted",
                fulfillmentService.shipPickList(id, request)));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<PickListDTO>> cancelPickList(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Pick list cancelled",
                fulfillmentService.cancelPickList(id)));
    }
}
