package com.inventory.backend.controller;

import com.inventory.backend.dto.ApiResponse;
import com.inventory.backend.dto.GlJournalEntryDTO;
import com.inventory.backend.dto.ValuationSummaryDTO;
import com.inventory.backend.service.ValuationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/valuation")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ValuationController {

    private final ValuationService valuationService;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ValuationSummaryDTO>> getSummary() {
        return ResponseEntity.ok(ApiResponse.ok(valuationService.getValuationSummary()));
    }

    @GetMapping("/gl-export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<List<GlJournalEntryDTO>>> getGlExport() {
        return ResponseEntity.ok(ApiResponse.ok(valuationService.getGlJournalEntries()));
    }

    @GetMapping(value = "/gl-export.csv", produces = "text/csv")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<String> getGlExportCsv() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=gl-journal-export.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(valuationService.exportGlCsv());
    }
}
