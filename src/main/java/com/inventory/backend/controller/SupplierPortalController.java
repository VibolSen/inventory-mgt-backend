package com.inventory.backend.controller;

import com.inventory.backend.dto.*;
import com.inventory.backend.service.SupplierPortalService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/portal/supplier")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class SupplierPortalController {

    private final SupplierPortalService portalService;

    @GetMapping("/asns")
    public ResponseEntity<ApiResponse<List<SupplierAsnDTO>>> getAsns(
            @RequestParam(required = false) Long supplierId) {
        return ResponseEntity.ok(ApiResponse.ok(portalService.getAsns(supplierId)));
    }

    @PostMapping("/asns")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF', 'SUPPLIER')")
    public ResponseEntity<ApiResponse<SupplierAsnDTO>> submitAsn(@RequestBody SupplierAsnRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Advance Shipping Notice (ASN) recorded", portalService.submitAsn(request)));
    }

    @GetMapping("/invoices")
    public ResponseEntity<ApiResponse<List<SupplierInvoiceDTO>>> getInvoices(
            @RequestParam(required = false) Long supplierId) {
        return ResponseEntity.ok(ApiResponse.ok(portalService.getInvoices(supplierId)));
    }

    @PostMapping("/invoices")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPPLIER')")
    public ResponseEntity<ApiResponse<SupplierInvoiceDTO>> submitInvoice(@RequestBody SupplierInvoiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Vendor invoice submitted for 3-way match", portalService.submitInvoice(request)));
    }

    @PostMapping("/invoices/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<SupplierInvoiceDTO>> approveInvoice(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Invoice approved for payment", portalService.approveInvoice(id)));
    }

    @PostMapping("/invoices/{id}/dispute")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<SupplierInvoiceDTO>> disputeInvoice(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(ApiResponse.ok("Invoice flagged as disputed", portalService.disputeInvoice(id, reason)));
    }

    @PatchMapping("/{supplierId}/lead-time")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> updateLeadTime(
            @PathVariable Long supplierId,
            @RequestBody Map<String, Integer> body) {
        int days = body != null && body.get("leadTimeDays") != null ? body.get("leadTimeDays") : 7;
        int updated = portalService.updateSupplierLeadTime(supplierId, days);
        return ResponseEntity.ok(ApiResponse.ok("Updated lead time across " + updated + " product(s)",
                Map.of("updatedProducts", updated, "leadTimeDays", days)));
    }
}
