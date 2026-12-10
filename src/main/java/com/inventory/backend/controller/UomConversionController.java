package com.inventory.backend.controller;

import com.inventory.backend.dto.ApiResponse;
import com.inventory.backend.dto.UomConversionDTO;
import com.inventory.backend.dto.UomConversionRequest;
import com.inventory.backend.service.UomConversionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/uom-conversions")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class UomConversionController {

    private final UomConversionService uomConversionService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<UomConversionDTO>>> getConversions(
            @RequestParam(required = false) Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(uomConversionService.getConversions(productId)));
    }

    @GetMapping("/barcode/{barcode}")
    public ResponseEntity<ApiResponse<UomConversionDTO>> getByBarcode(@PathVariable String barcode) {
        return ResponseEntity.ok(ApiResponse.ok(uomConversionService.getByBarcode(barcode)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<UomConversionDTO>> createConversion(@RequestBody UomConversionRequest request) {
        UomConversionDTO created = uomConversionService.createConversion(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("UOM conversion created", created));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteConversion(@PathVariable Long id) {
        uomConversionService.deleteConversion(id);
        return ResponseEntity.ok(ApiResponse.ok("UOM conversion removed", null));
    }
}
