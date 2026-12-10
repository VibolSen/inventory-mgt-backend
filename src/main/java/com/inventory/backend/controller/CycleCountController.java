package com.inventory.backend.controller;

import com.inventory.backend.dto.ApiResponse;
import com.inventory.backend.dto.CycleCountCreateRequest;
import com.inventory.backend.dto.CycleCountSessionDTO;
import com.inventory.backend.dto.CycleCountSubmitRequest;
import com.inventory.backend.model.enums.CycleCountStatus;
import com.inventory.backend.service.CycleCountService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cycle-counts")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class CycleCountController {

    private final CycleCountService cycleCountService;

    private boolean isBlindCounter(Authentication auth, Boolean blindOverride) {
        if (Boolean.TRUE.equals(blindOverride)) return true;
        if (auth == null) return true;
        boolean isSupervisor = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_MANAGER".equals(a.getAuthority()));
        return !isSupervisor;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CycleCountSessionDTO>>> getSessions(
            @RequestParam(required = false) CycleCountStatus status,
            @RequestParam(required = false) Boolean blind,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(
                cycleCountService.getSessions(status, isBlindCounter(auth, blind))));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CycleCountSessionDTO>> getSession(
            @PathVariable Long id,
            @RequestParam(required = false) Boolean blind,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(
                cycleCountService.getSession(id, isBlindCounter(auth, blind))));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<CycleCountSessionDTO>> createSession(
            @RequestBody CycleCountCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Cycle count session scheduled", cycleCountService.createSession(request)));
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<CycleCountSessionDTO>> startSession(
            @PathVariable Long id,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Cycle count started",
                cycleCountService.startSession(id, isBlindCounter(auth, null))));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<CycleCountSessionDTO>> submitCount(
            @PathVariable Long id,
            @RequestBody CycleCountSubmitRequest request,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Cycle count submitted",
                cycleCountService.submitCount(id, request, isBlindCounter(auth, null))));
    }

    @PostMapping("/{id}/reconcile")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<CycleCountSessionDTO>> reconcileSession(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Cycle count variance reconciled and stock adjusted",
                cycleCountService.reconcileSession(id)));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<CycleCountSessionDTO>> cancelSession(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Cycle count session cancelled",
                cycleCountService.cancelSession(id)));
    }
}
