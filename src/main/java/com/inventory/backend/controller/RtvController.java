package com.inventory.backend.controller;

import com.inventory.backend.dto.ApiResponse;
import com.inventory.backend.dto.ReturnToVendorDTO;
import com.inventory.backend.dto.ReturnToVendorRequest;
import com.inventory.backend.dto.RtvActionRequest;
import com.inventory.backend.model.enums.RtvStatus;
import com.inventory.backend.service.RtvService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rtv")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class RtvController {

    private final RtvService rtvService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ReturnToVendorDTO>>> getRtvs(
            @RequestParam(required = false) RtvStatus status,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) String query) {
        return ResponseEntity.ok(ApiResponse.ok(rtvService.filterRtvs(status, supplierId, productId, query)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<ReturnToVendorDTO>> createRtv(@RequestBody ReturnToVendorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Damaged items quarantined and RTV created", rtvService.createRtv(request)));
    }

    @PostMapping("/{id}/authorize")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ReturnToVendorDTO>> authorizeRtv(
            @PathVariable Long id,
            @RequestBody(required = false) RtvActionRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("RTV authorized with vendor RMA", rtvService.authorizeRtv(id, request)));
    }

    @PostMapping("/{id}/ship")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<ReturnToVendorDTO>> shipToVendor(
            @PathVariable Long id,
            @RequestBody(required = false) RtvActionRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Quarantined items shipped back to vendor", rtvService.shipToVendor(id, request)));
    }

    @PostMapping("/{id}/credit")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ReturnToVendorDTO>> recordCredit(
            @PathVariable Long id,
            @RequestBody(required = false) RtvActionRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Vendor credit recorded", rtvService.recordCredit(id, request)));
    }

    @PostMapping("/{id}/write-off")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ReturnToVendorDTO>> writeOff(
            @PathVariable Long id,
            @RequestBody(required = false) RtvActionRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Damaged goods formally written off", rtvService.writeOff(id, request)));
    }
}
