package com.inventory.backend.service;

import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.*;
import com.inventory.backend.model.enums.AdjustmentReasonCode;
import com.inventory.backend.model.enums.ApprovalStatus;
import com.inventory.backend.model.enums.TransactionType;
import com.inventory.backend.repository.*;
import com.inventory.backend.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class PlatformIntegrationService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final StockTransactionRepository transactionRepository;
    private final WebhookSubscriptionRepository webhookRepository;
    private final CurrentUserService currentUserService;

    public String exportProductsCsv() {
        StringBuilder sb = new StringBuilder("sku,name,barcode,unitPrice,costPrice,stockQuantity,minStockLevel,unitOfMeasure,status\n");
        for (Product p : productRepository.findAll()) {
            sb.append(csv(p.getSku())).append(',')
                    .append(csv(p.getName())).append(',')
                    .append(csv(p.getBarcode())).append(',')
                    .append(p.getUnitPrice()).append(',')
                    .append(p.getCostPrice()).append(',')
                    .append(p.getStockQuantity()).append(',')
                    .append(p.getMinStockLevel()).append(',')
                    .append(csv(p.getUnitOfMeasure())).append(',')
                    .append(p.getStatus()).append('\n');
        }
        return sb.toString();
    }

    public String exportAuditCsv() {
        StringBuilder sb = new StringBuilder("id,createdAt,sku,type,quantityChanged,balanceAfter,reasonCode,approvalStatus,referenceType,referenceId,notes\n");
        for (StockTransaction t : transactionRepository.findAllByOrderByCreatedAtDesc()) {
            sb.append(t.getId()).append(',')
                    .append(t.getCreatedAt() != null ? t.getCreatedAt() : "").append(',')
                    .append(t.getProduct() != null ? csv(t.getProduct().getSku()) : "").append(',')
                    .append(t.getType()).append(',')
                    .append(t.getQuantityChanged()).append(',')
                    .append(t.getBalanceAfter()).append(',')
                    .append(t.getReasonCode() != null ? t.getReasonCode() : "").append(',')
                    .append(t.getApprovalStatus()).append(',')
                    .append(csv(t.getReferenceType())).append(',')
                    .append(csv(t.getReferenceId())).append(',')
                    .append(csv(t.getNotes())).append('\n');
        }
        return sb.toString();
    }

    @Transactional
    public Map<String, Object> importProductsBatch(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
            throw new InvalidOperationException("Import payload must contain at least one product row.");
        }
        Category defaultCategory = categoryRepository.findAll().stream().findFirst()
                .orElseGet(() -> categoryRepository.save(Category.builder()
                        .name("General").description("Auto-created for batch import").build()));

        int created = 0, updated = 0;
        List<String> errors = new ArrayList<>();

        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> r = rows.get(i);
            String sku = r.get("sku") != null ? String.valueOf(r.get("sku")).trim().toUpperCase() : "";
            String name = r.get("name") != null ? String.valueOf(r.get("name")).trim() : "";
            if (sku.isEmpty() || name.isEmpty()) {
                errors.add("Row " + (i + 1) + ": sku and name are required.");
                continue;
            }
            Optional<Product> existing = productRepository.findBySkuIgnoreCase(sku);
            Product p = existing.orElseGet(() -> Product.builder()
                    .sku(sku)
                    .category(defaultCategory)
                    .unitPrice(BigDecimal.ZERO)
                    .costPrice(BigDecimal.ZERO)
                    .stockQuantity(0)
                    .minStockLevel(5)
                    .build());

            p.setName(name);
            if (r.get("unitPrice") != null) p.setUnitPrice(new BigDecimal(String.valueOf(r.get("unitPrice"))));
            if (r.get("costPrice") != null) p.setCostPrice(new BigDecimal(String.valueOf(r.get("costPrice"))));
            if (r.get("stockQuantity") != null) p.setStockQuantity(Integer.parseInt(String.valueOf(r.get("stockQuantity"))));
            if (r.get("minStockLevel") != null) p.setMinStockLevel(Integer.parseInt(String.valueOf(r.get("minStockLevel"))));

            productRepository.save(p);
            if (existing.isPresent()) updated++;
            else created++;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("created", created);
        result.put("updated", updated);
        result.put("errors", errors);
        return result;
    }

    public List<WebhookSubscription> getWebhooks() {
        return webhookRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public WebhookSubscription createWebhook(WebhookSubscription sub) {
        if (sub.getName() == null || sub.getName().isBlank() || sub.getTargetUrl() == null || sub.getTargetUrl().isBlank()) {
            throw new InvalidOperationException("Webhook name and targetUrl are required.");
        }
        if (sub.getEventType() == null || sub.getEventType().isBlank()) {
            sub.setEventType("STOCK_CHANGED");
        }
        if (sub.getActive() == null) sub.setActive(true);
        return webhookRepository.save(sub);
    }

    @Transactional
    public void deleteWebhook(Long id) {
        if (!webhookRepository.existsById(id)) {
            throw new ResourceNotFoundException("Webhook not found: " + id);
        }
        webhookRepository.deleteById(id);
    }

    /**
     * Offline mobile sync with timestamped conflict detection.
     */
    @Transactional
    public Map<String, Object> syncOfflineBatch(List<Map<String, Object>> events) {
        if (events == null || events.isEmpty()) {
            throw new InvalidOperationException("Offline sync batch cannot be empty.");
        }
        int applied = 0, conflicts = 0;
        List<Map<String, Object>> statuses = new ArrayList<>();

        for (Map<String, Object> ev : events) {
            String clientEventId = ev.get("clientEventId") != null ? String.valueOf(ev.get("clientEventId")) : UUID.randomUUID().toString();
            Long productId = ev.get("productId") != null ? Long.valueOf(String.valueOf(ev.get("productId"))) : null;
            int delta = ev.get("quantityDelta") != null ? Integer.parseInt(String.valueOf(ev.get("quantityDelta"))) : 0;
            LocalDateTime clientTs = ev.get("clientTimestamp") != null
                    ? LocalDateTime.parse(String.valueOf(ev.get("clientTimestamp")))
                    : LocalDateTime.now();

            Map<String, Object> itemResult = new LinkedHashMap<>();
            itemResult.put("clientEventId", clientEventId);

            if (productId == null) {
                itemResult.put("status", "REJECTED");
                itemResult.put("message", "Missing productId");
                statuses.add(itemResult);
                continue;
            }

            Optional<Product> opt = productRepository.findById(productId);
            if (opt.isEmpty()) {
                itemResult.put("status", "REJECTED");
                itemResult.put("message", "Product not found");
                statuses.add(itemResult);
                continue;
            }

            Product p = opt.get();
            if (p.getUpdatedAt() != null && p.getUpdatedAt().isAfter(clientTs)) {
                conflicts++;
                itemResult.put("status", "CONFLICT");
                itemResult.put("message", "Server record updated more recently than offline event (" + p.getUpdatedAt() + ")");
                statuses.add(itemResult);
                continue;
            }

            int before = p.getStockQuantity() != null ? p.getStockQuantity() : 0;
            int after = Math.max(0, before + delta);
            p.setStockQuantity(after);
            productRepository.save(p);

            transactionRepository.save(StockTransaction.builder()
                    .product(p)
                    .user(currentUserService.getCurrentUser())
                    .type(TransactionType.ADJUSTMENT)
                    .beforeBalance(before)
                    .quantityChanged(delta)
                    .balanceAfter(after)
                    .reasonCode(AdjustmentReasonCode.CYCLE_COUNT)
                    .approvalStatus(ApprovalStatus.APPROVED)
                    .referenceType("OFFLINE_SYNC")
                    .referenceId(clientEventId)
                    .deviceId(ev.get("deviceId") != null ? String.valueOf(ev.get("deviceId")) : "OFFLINE-MOBILE")
                    .notes("Synced from offline batch")
                    .build());

            applied++;
            itemResult.put("status", "APPLIED");
            itemResult.put("balanceAfter", after);
            statuses.add(itemResult);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("applied", applied);
        summary.put("conflicts", conflicts);
        summary.put("results", statuses);
        return summary;
    }

    private String csv(String v) {
        if (v == null) return "";
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
