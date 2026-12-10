package com.inventory.backend.controller;

import com.inventory.backend.dto.ApiResponse;
import com.inventory.backend.dto.OrderReturnCreateRequest;
import com.inventory.backend.dto.OrderReturnDTO;
import com.inventory.backend.dto.OrderReturnProcessRequest;
import com.inventory.backend.model.enums.OrderReturnStatus;
import com.inventory.backend.service.OrderReturnService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/returns")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class OrderReturnController {

    private final OrderReturnService orderReturnService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<OrderReturnDTO>>> getReturns(
            @RequestParam(required = false) OrderReturnStatus status) {
        return ResponseEntity.ok(ApiResponse.ok(orderReturnService.getReturns(status)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<OrderReturnDTO>> createReturn(@RequestBody OrderReturnCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Order return (RMA) logged", orderReturnService.createReturn(request)));
    }

    @PostMapping("/{id}/process")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<OrderReturnDTO>> processReturn(
            @PathVariable Long id,
            @RequestBody(required = false) OrderReturnProcessRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Return dispositions applied",
                orderReturnService.processReturn(id, request)));
    }
}
