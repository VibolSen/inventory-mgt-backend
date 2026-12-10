package com.inventory.backend.service;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReorderingService {

    private final ProductRepository productRepository;
    private final ProductService productService;
    private final ShipmentService shipmentService;

    public List<ReorderSuggestionDTO> getReorderSuggestions() {
        return productRepository.findAll().stream()
                .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
                .filter(this::isBelowReorderPoint)
                .map(this::toSuggestionDTO)
                .sorted(Comparator.comparing(ReorderSuggestionDTO::getCurrentStock))
                .collect(Collectors.toList());
    }

    @Transactional
    public ProductDTO updateThresholds(Long productId, ReorderThresholdRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

        if (request.getReorderPoint() != null) {
            if (request.getReorderPoint() < 0) {
                throw new InvalidOperationException("reorderPoint cannot be negative.");
            }
            product.setReorderPoint(request.getReorderPoint());
        }
        if (request.getMaxStockLevel() != null) {
            if (request.getMaxStockLevel() <= 0) {
                throw new InvalidOperationException("maxStockLevel must be positive.");
            }
            product.setMaxStockLevel(request.getMaxStockLevel());
        }
        if (request.getLeadTimeDays() != null) {
            if (request.getLeadTimeDays() < 0) {
                throw new InvalidOperationException("leadTimeDays cannot be negative.");
            }
            product.setLeadTimeDays(request.getLeadTimeDays());
        }

        return productService.toDTO(productRepository.save(product));
    }

    @Transactional
    public List<ShipmentDTO> generateConsolidatedDraftPos(GenerateDraftPosRequest request) {
        List<ReorderSuggestionDTO> suggestions = getReorderSuggestions();

        if (request != null && request.getProductIds() != null && !request.getProductIds().isEmpty()) {
            Set<Long> allowedIds = new HashSet<>(request.getProductIds());
            suggestions = suggestions.stream()
                    .filter(s -> allowedIds.contains(s.getProductId()))
                    .collect(Collectors.toList());
        }

        List<ReorderSuggestionDTO> eligible = suggestions.stream()
                .filter(s -> s.getSupplierId() != null && s.getSuggestedOrderQuantity() > 0)
                .collect(Collectors.toList());

        if (eligible.isEmpty()) {
            throw new InvalidOperationException(
                    "No eligible below-reorder products with an assigned supplier found.");
        }

        Map<Long, List<ReorderSuggestionDTO>> bySupplier = eligible.stream()
                .collect(Collectors.groupingBy(ReorderSuggestionDTO::getSupplierId, LinkedHashMap::new, Collectors.toList()));

        String notePrefix = (request != null && request.getNotes() != null && !request.getNotes().isBlank())
                ? request.getNotes().trim() + " | "
                : "";

        List<ShipmentDTO> createdPos = new ArrayList<>();
        for (Map.Entry<Long, List<ReorderSuggestionDTO>> entry : bySupplier.entrySet()) {
            Long supplierId = entry.getKey();
            List<ReorderSuggestionDTO> lines = entry.getValue();

            int maxLeadDays = lines.stream()
                    .mapToInt(l -> l.getLeadTimeDays() != null ? l.getLeadTimeDays() : 7)
                    .max()
                    .orElse(7);

            List<ShipmentItemRequest> items = lines.stream()
                    .map(l -> ShipmentItemRequest.builder()
                            .productId(l.getProductId())
                            .orderedQuantity(l.getSuggestedOrderQuantity())
                            .unitCost(l.getUnitCost())
                            .build())
                    .collect(Collectors.toList());

            ShipmentCreateRequest poReq = ShipmentCreateRequest.builder()
                    .supplierId(supplierId)
                    .expectedDate(LocalDate.now().plusDays(maxLeadDays))
                    .notes(notePrefix + "Auto-generated consolidated replenishment PO (" + lines.size() + " SKU(s))")
                    .items(items)
                    .build();

            createdPos.add(shipmentService.createShipment(poReq));
        }

        return createdPos;
    }

    private boolean isBelowReorderPoint(Product p) {
        int current = p.getStockQuantity() != null ? p.getStockQuantity() : 0;
        int effectiveReorder = effectiveReorderPoint(p);
        return current <= effectiveReorder;
    }

    private int effectiveReorderPoint(Product p) {
        if (p.getReorderPoint() != null) return p.getReorderPoint();
        return p.getMinStockLevel() != null ? p.getMinStockLevel() : 5;
    }

    private int effectiveMaxStock(Product p) {
        int rop = effectiveReorderPoint(p);
        if (p.getMaxStockLevel() != null && p.getMaxStockLevel() > rop) {
            return p.getMaxStockLevel();
        }
        return Math.max(rop * 2, 20);
    }

    private ReorderSuggestionDTO toSuggestionDTO(Product p) {
        int current = p.getStockQuantity() != null ? p.getStockQuantity() : 0;
        int rop = effectiveReorderPoint(p);
        int maxStock = effectiveMaxStock(p);
        int suggestedQty = Math.max(1, maxStock - current);
        BigDecimal unitCost = p.getCostPrice() != null ? p.getCostPrice() : BigDecimal.ZERO;
        BigDecimal estCost = unitCost.multiply(BigDecimal.valueOf(suggestedQty));

        return ReorderSuggestionDTO.builder()
                .productId(p.getId())
                .productSku(p.getSku())
                .productName(p.getName())
                .supplierId(p.getSupplier() != null ? p.getSupplier().getId() : null)
                .supplierName(p.getSupplier() != null ? p.getSupplier().getName() : null)
                .currentStock(current)
                .effectiveReorderPoint(rop)
                .targetMaxStock(maxStock)
                .leadTimeDays(p.getLeadTimeDays() != null ? p.getLeadTimeDays() : 7)
                .suggestedOrderQuantity(suggestedQty)
                .unitCost(unitCost)
                .estimatedOrderCost(estCost)
                .build();
    }
}
