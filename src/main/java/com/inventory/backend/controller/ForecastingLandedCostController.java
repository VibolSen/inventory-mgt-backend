package com.inventory.backend.controller;

import com.inventory.backend.dto.ApiResponse;
import com.inventory.backend.service.ForecastingLandedCostService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ForecastingLandedCostController {

    private final ForecastingLandedCostService service;

    @GetMapping("/forecasting/recommendations")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getForecast(
            @RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(ApiResponse.ok(service.getDemandForecast(days)));
    }

    @PostMapping("/landed-cost/shipments/{shipmentId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> calculateLandedCost(
            @PathVariable Long shipmentId,
            @RequestBody Map<String, Object> body) {
        String currency = body.get("currency") != null ? String.valueOf(body.get("currency")) : "USD";
        BigDecimal rate = toDecimal(body.get("exchangeRate"), BigDecimal.ONE);
        BigDecimal freight = toDecimal(body.get("freightCost"), BigDecimal.ZERO);
        BigDecimal duty = toDecimal(body.get("customsDuty"), BigDecimal.ZERO);
        BigDecimal ins = toDecimal(body.get("insuranceCost"), BigDecimal.ZERO);
        return ResponseEntity.ok(ApiResponse.ok("Landed cost calculated",
                service.calculateAndApplyLandedCost(shipmentId, currency, rate, freight, duty, ins)));
    }

    private BigDecimal toDecimal(Object v, BigDecimal fallback) {
        if (v == null || String.valueOf(v).isBlank()) return fallback;
        return new BigDecimal(String.valueOf(v));
    }
}
