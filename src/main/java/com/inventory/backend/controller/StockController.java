package com.inventory.backend.controller;

import com.inventory.backend.dto.AdjustmentApprovalRequest;
import com.inventory.backend.dto.ApiResponse;
import com.inventory.backend.dto.PagedResponse;
import com.inventory.backend.dto.StockAdjustmentRequest;
import com.inventory.backend.dto.StockTransactionDTO;
import com.inventory.backend.model.enums.ApprovalStatus;
import com.inventory.backend.model.enums.TransactionType;
import com.inventory.backend.service.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/stock")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class StockController {

    private final StockService stockService;

    @GetMapping("/transactions")
    public ResponseEntity<ApiResponse<List<StockTransactionDTO>>> getTransactions(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        List<StockTransactionDTO> list = stockService.filterTransactions(productId, type, start, end);
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @GetMapping("/transactions/paged")
    public ResponseEntity<ApiResponse<PagedResponse<StockTransactionDTO>>> getTransactionsPaged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.ok(stockService.getTransactionsPaged(page, size)));
    }

    @PostMapping("/adjust")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<StockTransactionDTO>> adjustStock(@RequestBody StockAdjustmentRequest request) {
        StockTransactionDTO result = stockService.adjustStock(request);
        String msg = result.getApprovalStatus() == ApprovalStatus.PENDING_APPROVAL
                ? "Adjustment exceeds threshold and has been queued for supervisor approval"
                : "Stock adjusted successfully";
        return ResponseEntity.ok(ApiResponse.ok(msg, result));
    }

    @GetMapping("/adjustments/pending")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<StockTransactionDTO>>> getPendingAdjustments() {
        return ResponseEntity.ok(ApiResponse.ok(stockService.getPendingAdjustments()));
    }

    @PostMapping("/adjustments/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<StockTransactionDTO>> approveAdjustment(
            @PathVariable Long id,
            @RequestBody(required = false) AdjustmentApprovalRequest request) {
        StockTransactionDTO result = stockService.approveAdjustment(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Stock adjustment approved and applied", result));
    }

    @PostMapping("/adjustments/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<StockTransactionDTO>> rejectAdjustment(
            @PathVariable Long id,
            @RequestBody(required = false) AdjustmentApprovalRequest request) {
        StockTransactionDTO result = stockService.rejectAdjustment(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Stock adjustment rejected", result));
    }
}
