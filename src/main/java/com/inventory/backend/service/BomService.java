package com.inventory.backend.service;

import com.inventory.backend.dto.BomItemDTO;
import com.inventory.backend.dto.BomItemRequest;
import com.inventory.backend.dto.BundleSummaryDTO;
import com.inventory.backend.dto.KitOperationRequest;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.ProductBomItem;
import com.inventory.backend.model.StockTransaction;
import com.inventory.backend.model.enums.AdjustmentReasonCode;
import com.inventory.backend.model.enums.ApprovalStatus;
import com.inventory.backend.model.enums.TransactionType;
import com.inventory.backend.repository.ProductBomItemRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.StockTransactionRepository;
import com.inventory.backend.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BomService {

    private final ProductBomItemRepository bomRepository;
    private final ProductRepository productRepository;
    private final StockTransactionRepository stockTransactionRepository;
    private final WarehouseService warehouseService;
    private final CurrentUserService currentUserService;

    public List<BundleSummaryDTO> getAllBundles() {
        return productRepository.findByBundleTrueOrderByNameAsc().stream()
                .map(this::toBundleSummary)
                .collect(Collectors.toList());
    }

    public BundleSummaryDTO getBundleBom(Long parentProductId) {
        Product parent = productRepository.findById(parentProductId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent product not found: " + parentProductId));
        return toBundleSummary(parent);
    }

    @Transactional
    public BundleSummaryDTO upsertBomItem(BomItemRequest request) {
        if (request.getParentProductId() == null || request.getComponentProductId() == null) {
            throw new InvalidOperationException("Parent and component product IDs are required.");
        }
        if (request.getParentProductId().equals(request.getComponentProductId())) {
            throw new InvalidOperationException("A product cannot be a BOM component of itself.");
        }
        if (request.getQuantityRequired() == null || request.getQuantityRequired() <= 0) {
            throw new InvalidOperationException("quantityRequired must be positive.");
        }

        Product parent = productRepository.findById(request.getParentProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Parent product not found: " + request.getParentProductId()));
        Product component = productRepository.findById(request.getComponentProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Component product not found: " + request.getComponentProductId()));

        // Guard against direct circular dependency
        if (bomRepository.findByParentProductIdAndComponentProductId(component.getId(), parent.getId()).isPresent()) {
            throw new InvalidOperationException("Circular BOM detected: component already contains this parent.");
        }

        ProductBomItem item = bomRepository
                .findByParentProductIdAndComponentProductId(parent.getId(), component.getId())
                .orElseGet(() -> ProductBomItem.builder()
                        .parentProduct(parent)
                        .componentProduct(component)
                        .build());

        item.setQuantityRequired(request.getQuantityRequired());
        item.setNotes(request.getNotes());
        bomRepository.save(item);

        if (!Boolean.TRUE.equals(parent.getBundle())) {
            parent.setBundle(true);
            productRepository.save(parent);
        }

        return toBundleSummary(parent);
    }

    @Transactional
    public void deleteBomItem(Long bomItemId) {
        ProductBomItem item = bomRepository.findById(bomItemId)
                .orElseThrow(() -> new ResourceNotFoundException("BOM item not found: " + bomItemId));
        Product parent = item.getParentProduct();
        bomRepository.delete(item);
        if (!bomRepository.existsByParentProductId(parent.getId())) {
            parent.setBundle(false);
            productRepository.save(parent);
        }
    }

    @Transactional
    public BundleSummaryDTO assembleBundle(Long parentProductId, KitOperationRequest request) {
        int qty = (request != null && request.getQuantity() != null) ? request.getQuantity() : 0;
        if (qty <= 0) {
            throw new InvalidOperationException("Assembly quantity must be positive.");
        }

        Product parent = productRepository.findById(parentProductId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent bundle product not found: " + parentProductId));
        List<ProductBomItem> bomItems = bomRepository.findByParentProductIdOrderByIdAsc(parentProductId);
        if (bomItems.isEmpty()) {
            throw new InvalidOperationException("Product " + parent.getSku() + " has no BOM components configured.");
        }

        // 1. Validate sufficient stock for all components before mutating anything
        for (ProductBomItem bom : bomItems) {
            Product comp = bom.getComponentProduct();
            int requiredTotal = bom.getQuantityRequired() * qty;
            if (comp.getStockQuantity() < requiredTotal) {
                throw new InvalidOperationException(
                        "Insufficient stock for component " + comp.getSku()
                                + ": need " + requiredTotal + ", available " + comp.getStockQuantity());
            }
        }

        String refId = "KIT-ASM-" + parent.getSku() + "-" + System.currentTimeMillis();
        String noteSuffix = (request != null && request.getNotes() != null && !request.getNotes().isBlank())
                ? " | " + request.getNotes().trim()
                : "";

        // 2. Deduct each component
        for (ProductBomItem bom : bomItems) {
            Product comp = bom.getComponentProduct();
            int deduct = bom.getQuantityRequired() * qty;
            int before = comp.getStockQuantity();
            comp.setStockQuantity(before - deduct);
            productRepository.save(comp);

            if (request != null && request.getLocationId() != null) {
                warehouseService.adjustBalance(comp.getId(), request.getLocationId(), -deduct);
            }

            stockTransactionRepository.save(StockTransaction.builder()
                    .product(comp)
                    .user(currentUserService.getCurrentUser())
                    .type(TransactionType.ADJUSTMENT)
                    .beforeBalance(before)
                    .quantityChanged(-deduct)
                    .balanceAfter(comp.getStockQuantity())
                    .reasonCode(AdjustmentReasonCode.OTHER)
                    .approvalStatus(ApprovalStatus.APPROVED)
                    .referenceType("KIT_ASSEMBLY")
                    .referenceId(refId)
                    .notes("Consumed for assembling " + qty + "x " + parent.getSku() + noteSuffix)
                    .build());
        }

        // 3. Increment parent bundle stock
        int parentBefore = parent.getStockQuantity();
        parent.setStockQuantity(parentBefore + qty);
        productRepository.save(parent);

        if (request != null && request.getLocationId() != null) {
            warehouseService.adjustBalance(parent.getId(), request.getLocationId(), qty);
        }

        stockTransactionRepository.save(StockTransaction.builder()
                .product(parent)
                .user(currentUserService.getCurrentUser())
                .type(TransactionType.ADJUSTMENT)
                .beforeBalance(parentBefore)
                .quantityChanged(qty)
                .balanceAfter(parent.getStockQuantity())
                .reasonCode(AdjustmentReasonCode.OTHER)
                .approvalStatus(ApprovalStatus.APPROVED)
                .referenceType("KIT_ASSEMBLY")
                .referenceId(refId)
                .notes("Assembled " + qty + " kit(s) from BOM components" + noteSuffix)
                .build());

        return toBundleSummary(parent);
    }

    @Transactional
    public BundleSummaryDTO disassembleBundle(Long parentProductId, KitOperationRequest request) {
        int qty = (request != null && request.getQuantity() != null) ? request.getQuantity() : 0;
        if (qty <= 0) {
            throw new InvalidOperationException("Disassembly quantity must be positive.");
        }

        Product parent = productRepository.findById(parentProductId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent bundle product not found: " + parentProductId));
        if (parent.getStockQuantity() < qty) {
            throw new InvalidOperationException(
                    "Insufficient bundle stock for " + parent.getSku()
                            + ": need " + qty + ", available " + parent.getStockQuantity());
        }
        List<ProductBomItem> bomItems = bomRepository.findByParentProductIdOrderByIdAsc(parentProductId);
        if (bomItems.isEmpty()) {
            throw new InvalidOperationException("Product " + parent.getSku() + " has no BOM components configured.");
        }

        String refId = "KIT-DIS-" + parent.getSku() + "-" + System.currentTimeMillis();
        String noteSuffix = (request != null && request.getNotes() != null && !request.getNotes().isBlank())
                ? " | " + request.getNotes().trim()
                : "";

        // 1. Deduct bundle stock
        int parentBefore = parent.getStockQuantity();
        parent.setStockQuantity(parentBefore - qty);
        productRepository.save(parent);

        if (request != null && request.getLocationId() != null) {
            warehouseService.adjustBalance(parent.getId(), request.getLocationId(), -qty);
        }

        stockTransactionRepository.save(StockTransaction.builder()
                .product(parent)
                .user(currentUserService.getCurrentUser())
                .type(TransactionType.ADJUSTMENT)
                .beforeBalance(parentBefore)
                .quantityChanged(-qty)
                .balanceAfter(parent.getStockQuantity())
                .reasonCode(AdjustmentReasonCode.OTHER)
                .approvalStatus(ApprovalStatus.APPROVED)
                .referenceType("KIT_DISASSEMBLY")
                .referenceId(refId)
                .notes("Disassembled " + qty + " kit(s) back to components" + noteSuffix)
                .build());

        // 2. Restore each component
        for (ProductBomItem bom : bomItems) {
            Product comp = bom.getComponentProduct();
            int restore = bom.getQuantityRequired() * qty;
            int before = comp.getStockQuantity();
            comp.setStockQuantity(before + restore);
            productRepository.save(comp);

            if (request != null && request.getLocationId() != null) {
                warehouseService.adjustBalance(comp.getId(), request.getLocationId(), restore);
            }

            stockTransactionRepository.save(StockTransaction.builder()
                    .product(comp)
                    .user(currentUserService.getCurrentUser())
                    .type(TransactionType.ADJUSTMENT)
                    .beforeBalance(before)
                    .quantityChanged(restore)
                    .balanceAfter(comp.getStockQuantity())
                    .reasonCode(AdjustmentReasonCode.OTHER)
                    .approvalStatus(ApprovalStatus.APPROVED)
                    .referenceType("KIT_DISASSEMBLY")
                    .referenceId(refId)
                    .notes("Restored from disassembling " + qty + "x " + parent.getSku() + noteSuffix)
                    .build());
        }

        return toBundleSummary(parent);
    }

    private BundleSummaryDTO toBundleSummary(Product parent) {
        List<ProductBomItem> items = bomRepository.findByParentProductIdOrderByIdAsc(parent.getId());
        List<BomItemDTO> componentDTOs = items.stream()
                .map(i -> {
                    int avail = i.getComponentProduct().getStockQuantity() != null
                            ? i.getComponentProduct().getStockQuantity() : 0;
                    int maxKits = i.getQuantityRequired() > 0 ? (avail / i.getQuantityRequired()) : 0;
                    return BomItemDTO.builder()
                            .id(i.getId())
                            .parentProductId(parent.getId())
                            .componentProductId(i.getComponentProduct().getId())
                            .componentSku(i.getComponentProduct().getSku())
                            .componentName(i.getComponentProduct().getName())
                            .quantityRequired(i.getQuantityRequired())
                            .componentAvailableStock(avail)
                            .maxKitsFromComponent(maxKits)
                            .notes(i.getNotes())
                            .build();
                })
                .collect(Collectors.toList());

        int buildable = componentDTOs.isEmpty()
                ? 0
                : componentDTOs.stream().mapToInt(BomItemDTO::getMaxKitsFromComponent).min().orElse(0);

        return BundleSummaryDTO.builder()
                .parentProductId(parent.getId())
                .parentSku(parent.getSku())
                .parentName(parent.getName())
                .currentBundleStock(parent.getStockQuantity())
                .buildableQuantity(buildable)
                .components(componentDTOs)
                .build();
    }
}
