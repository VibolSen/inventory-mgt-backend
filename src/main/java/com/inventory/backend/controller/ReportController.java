package com.inventory.backend.controller;

import com.inventory.backend.dto.ApiResponse;
import com.inventory.backend.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/abc")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getAbc() {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getAbcClassification()));
    }

    @GetMapping("/aging")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getAging() {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getAgingBands()));
    }

    @GetMapping("/shrinkage")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getShrinkage() {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getShrinkageSummary()));
    }

    @GetMapping("/turnover")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getTurnover() {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getTurnoverSummary()));
    }
}
