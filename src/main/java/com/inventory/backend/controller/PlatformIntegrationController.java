package com.inventory.backend.controller;

import com.inventory.backend.dto.ApiResponse;
import com.inventory.backend.model.WebhookSubscription;
import com.inventory.backend.service.PlatformIntegrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/platform")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class PlatformIntegrationController {

    private final PlatformIntegrationService service;

    @GetMapping(value = "/export/products.csv", produces = "text/csv")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<String> exportProductsCsv() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=products-export.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(service.exportProductsCsv());
    }

    @GetMapping(value = "/export/audit.csv", produces = "text/csv")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<String> exportAuditCsv() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=audit-log-export.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(service.exportAuditCsv());
    }

    @PostMapping("/import/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> importProducts(
            @RequestBody List<Map<String, Object>> rows) {
        return ResponseEntity.ok(ApiResponse.ok("Batch product import complete", service.importProductsBatch(rows)));
    }

    @GetMapping("/webhooks")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<WebhookSubscription>>> getWebhooks() {
        return ResponseEntity.ok(ApiResponse.ok(service.getWebhooks()));
    }

    @PostMapping("/webhooks")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<WebhookSubscription>> createWebhook(@RequestBody WebhookSubscription sub) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Webhook subscription created", service.createWebhook(sub)));
    }

    @DeleteMapping("/webhooks/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteWebhook(@PathVariable Long id) {
        service.deleteWebhook(id);
        return ResponseEntity.ok(ApiResponse.ok("Webhook deleted", null));
    }

    @PostMapping("/sync/offline-batch")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> syncOfflineBatch(
            @RequestBody List<Map<String, Object>> events) {
        return ResponseEntity.ok(ApiResponse.ok("Offline sync processed", service.syncOfflineBatch(events)));
    }
}
