package com.inventory.backend.service;

import com.inventory.backend.dto.CycleCountCreateRequest;
import com.inventory.backend.dto.CycleCountItemDTO;
import com.inventory.backend.dto.CycleCountSessionDTO;
import com.inventory.backend.dto.CycleCountSubmitRequest;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.*;
import com.inventory.backend.model.enums.AdjustmentReasonCode;
import com.inventory.backend.model.enums.ApprovalStatus;
import com.inventory.backend.model.enums.CycleCountStatus;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.model.enums.TransactionType;
import com.inventory.backend.repository.*;
import com.inventory.backend.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CycleCountService {

    private final CycleCountSessionRepository sessionRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final StorageLocationRepository locationRepository;
    private final InventoryBalanceRepository balanceRepository;
    private final StockTransactionRepository stockTransactionRepository;
    private final WarehouseService warehouseService;
    private final CurrentUserService currentUserService;

    public List<CycleCountSessionDTO> getSessions(CycleCountStatus status, boolean hideExpectedForBlind) {
        List<CycleCountSession> sessions = status != null
                ? sessionRepository.findByStatusOrderByCreatedAtDesc(status)
                : sessionRepository.findAllByOrderByCreatedAtDesc();
        return sessions.stream()
                .map(s -> toDTO(s, hideExpectedForBlind))
                .collect(Collectors.toList());
    }

    public CycleCountSessionDTO getSession(Long id, boolean hideExpectedForBlind) {
        CycleCountSession session = findEntity(id);
        return toDTO(session, hideExpectedForBlind);
    }

    @Transactional
    public CycleCountSessionDTO createSession(CycleCountCreateRequest request) {
        StorageLocation location = null;
        Warehouse warehouse = null;

        if (request.getLocationId() != null) {
            location = locationRepository.findById(request.getLocationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Storage location not found: " + request.getLocationId()));
            warehouse = location.getWarehouse();
        } else if (request.getWarehouseId() != null) {
            warehouse = warehouseRepository.findById(request.getWarehouseId())
                    .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found: " + request.getWarehouseId()));
        }

        List<Product> targetProducts;
        if (request.getProductIds() != null && !request.getProductIds().isEmpty()) {
            targetProducts = productRepository.findAllById(request.getProductIds());
        } else if (location != null) {
            List<InventoryBalance> balances = balanceRepository.findByLocationId(location.getId());
            targetProducts = balances.stream().map(InventoryBalance::getProduct).collect(Collectors.toList());
            if (targetProducts.isEmpty()) {
                targetProducts = productRepository.findAll().stream()
                        .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
                        .collect(Collectors.toList());
            }
        } else {
            targetProducts = productRepository.findAll().stream()
                    .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
                    .collect(Collectors.toList());
        }

        if (targetProducts.isEmpty()) {
            throw new InvalidOperationException("No products available to include in this cycle count session.");
        }

        CycleCountSession session = CycleCountSession.builder()
                .sessionNumber("CC-" + System.currentTimeMillis())
                .warehouse(warehouse)
                .location(location)
                .status(CycleCountStatus.SCHEDULED)
                .blindMode(request.getBlindMode() != null ? request.getBlindMode() : true)
                .notes(request.getNotes())
                .build();

        for (Product product : targetProducts) {
            int expectedQty;
            if (location != null) {
                expectedQty = balanceRepository.findByProductIdAndLocationId(product.getId(), location.getId())
                        .map(b -> b.getOnHandQty() != null ? b.getOnHandQty() : 0)
                        .orElse(0);
            } else {
                expectedQty = product.getStockQuantity() != null ? product.getStockQuantity() : 0;
            }

            session.getItems().add(CycleCountItem.builder()
                    .session(session)
                    .product(product)
                    .location(location)
                    .expectedQuantity(expectedQty)
                    .recountRequired(false)
                    .reconciled(false)
                    .build());
        }

        return toDTO(sessionRepository.save(session), false);
    }

    @Transactional
    public CycleCountSessionDTO startSession(Long id, boolean hideExpectedForBlind) {
        CycleCountSession session = findEntity(id);
        if (session.getStatus() != CycleCountStatus.SCHEDULED) {
            throw new InvalidOperationException("Only SCHEDULED sessions can be started.");
        }
        session.setStatus(CycleCountStatus.IN_PROGRESS);
        session.setStartedAt(LocalDateTime.now());
        return toDTO(sessionRepository.save(session), hideExpectedForBlind);
    }

    @Transactional
    public CycleCountSessionDTO submitCount(Long id, CycleCountSubmitRequest request, boolean hideExpectedForBlind) {
        CycleCountSession session = findEntity(id);
        if (session.getStatus() != CycleCountStatus.IN_PROGRESS
                && session.getStatus() != CycleCountStatus.RECOUNT_REQUIRED
                && session.getStatus() != CycleCountStatus.SCHEDULED) {
            throw new InvalidOperationException("Cannot submit counts for session in status: " + session.getStatus());
        }
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new InvalidOperationException("At least one counted item entry is required.");
        }

        if (session.getStartedAt() == null) {
            session.setStartedAt(LocalDateTime.now());
        }

        Map<Long, CycleCountItem> itemMap = session.getItems().stream()
                .collect(Collectors.toMap(CycleCountItem::getId, i -> i));

        boolean isRecountPass = session.getStatus() == CycleCountStatus.RECOUNT_REQUIRED;

        for (CycleCountSubmitRequest.ItemCountEntry entry : request.getItems()) {
            CycleCountItem item = itemMap.get(entry.getItemId());
            if (item == null) {
                throw new ResourceNotFoundException("Cycle count item not found in session: " + entry.getItemId());
            }
            if (entry.getCountedQuantity() == null || entry.getCountedQuantity() < 0) {
                throw new InvalidOperationException("Counted quantity must be >= 0.");
            }
            if (entry.getNotes() != null) {
                item.setNotes(entry.getNotes());
            }

            if (isRecountPass && Boolean.TRUE.equals(item.getRecountRequired())) {
                item.setRecountedQuantity(entry.getCountedQuantity());
                int diff = entry.getCountedQuantity() - item.getExpectedQuantity();
                item.setVariance(diff);
                if (diff == 0) {
                    item.setRecountRequired(false);
                    item.setReconciled(true);
                }
            } else {
                item.setCountedQuantity(entry.getCountedQuantity());
                int diff = entry.getCountedQuantity() - item.getExpectedQuantity();
                item.setVariance(diff);
                if (diff != 0) {
                    item.setRecountRequired(true);
                    item.setReconciled(false);
                } else {
                    item.setRecountRequired(false);
                    item.setReconciled(true);
                }
            }
        }

        boolean anyVariance = session.getItems().stream()
                .anyMatch(i -> i.getVariance() != null && i.getVariance() != 0);
        boolean allCounted = session.getItems().stream()
                .allMatch(i -> i.getCountedQuantity() != null);

        if (anyVariance) {
            session.setStatus(CycleCountStatus.RECOUNT_REQUIRED);
        } else if (allCounted) {
            session.setStatus(CycleCountStatus.COMPLETED);
            session.setCompletedAt(LocalDateTime.now());
        } else {
            session.setStatus(CycleCountStatus.IN_PROGRESS);
        }

        return toDTO(sessionRepository.save(session), hideExpectedForBlind);
    }

    @Transactional
    public CycleCountSessionDTO reconcileSession(Long id) {
        CycleCountSession session = findEntity(id);
        if (session.getStatus() == CycleCountStatus.COMPLETED || session.getStatus() == CycleCountStatus.CANCELLED) {
            throw new InvalidOperationException("Session is already finalized: " + session.getStatus());
        }

        for (CycleCountItem item : session.getItems()) {
            Integer finalCount = item.getRecountedQuantity() != null
                    ? item.getRecountedQuantity()
                    : item.getCountedQuantity();
            if (finalCount == null) {
                continue;
            }
            int diff = finalCount - item.getExpectedQuantity();
            item.setVariance(diff);

            if (diff != 0 && !Boolean.TRUE.equals(item.getReconciled())) {
                Product product = item.getProduct();
                int before = product.getStockQuantity() != null ? product.getStockQuantity() : 0;
                int after = Math.max(0, before + diff);
                product.setStockQuantity(after);
                productRepository.save(product);

                if (item.getLocation() != null) {
                    warehouseService.adjustBalance(product.getId(), item.getLocation().getId(), diff);
                }

                stockTransactionRepository.save(StockTransaction.builder()
                        .product(product)
                        .user(currentUserService.getCurrentUser())
                        .type(TransactionType.ADJUSTMENT)
                        .beforeBalance(before)
                        .quantityChanged(diff)
                        .balanceAfter(after)
                        .reasonCode(AdjustmentReasonCode.CYCLE_COUNT)
                        .approvalStatus(ApprovalStatus.APPROVED)
                        .referenceType("CYCLE_COUNT")
                        .referenceId(session.getSessionNumber())
                        .notes("Cycle count variance reconciled (expected " + item.getExpectedQuantity()
                                + ", counted " + finalCount + ")")
                        .build());
            }

            item.setRecountRequired(false);
            item.setReconciled(true);
        }

        session.setStatus(CycleCountStatus.COMPLETED);
        session.setCompletedAt(LocalDateTime.now());
        return toDTO(sessionRepository.save(session), false);
    }

    @Transactional
    public CycleCountSessionDTO cancelSession(Long id) {
        CycleCountSession session = findEntity(id);
        if (session.getStatus() == CycleCountStatus.COMPLETED) {
            throw new InvalidOperationException("Cannot cancel a COMPLETED cycle count session.");
        }
        session.setStatus(CycleCountStatus.CANCELLED);
        return toDTO(sessionRepository.save(session), false);
    }

    private CycleCountSession findEntity(Long id) {
        return sessionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cycle count session not found: " + id));
    }

    private CycleCountSessionDTO toDTO(CycleCountSession s, boolean hideExpectedForBlind) {
        boolean mask = hideExpectedForBlind
                && Boolean.TRUE.equals(s.getBlindMode())
                && s.getStatus() != CycleCountStatus.COMPLETED
                && s.getStatus() != CycleCountStatus.CANCELLED;

        List<CycleCountItemDTO> itemDTOs = s.getItems().stream()
                .map(i -> CycleCountItemDTO.builder()
                        .id(i.getId())
                        .productId(i.getProduct().getId())
                        .productSku(i.getProduct().getSku())
                        .productName(i.getProduct().getName())
                        .locationId(i.getLocation() != null ? i.getLocation().getId() : null)
                        .locationCode(i.getLocation() != null ? i.getLocation().getCode() : null)
                        .expectedQuantity(mask ? null : i.getExpectedQuantity())
                        .countedQuantity(i.getCountedQuantity())
                        .recountedQuantity(i.getRecountedQuantity())
                        .variance(mask ? null : i.getVariance())
                        .recountRequired(Boolean.TRUE.equals(i.getRecountRequired()))
                        .reconciled(Boolean.TRUE.equals(i.getReconciled()))
                        .notes(i.getNotes())
                        .build())
                .collect(Collectors.toList());

        return CycleCountSessionDTO.builder()
                .id(s.getId())
                .sessionNumber(s.getSessionNumber())
                .warehouseId(s.getWarehouse() != null ? s.getWarehouse().getId() : null)
                .warehouseName(s.getWarehouse() != null ? s.getWarehouse().getName() : null)
                .locationId(s.getLocation() != null ? s.getLocation().getId() : null)
                .locationCode(s.getLocation() != null ? s.getLocation().getCode() : null)
                .status(s.getStatus())
                .blindMode(Boolean.TRUE.equals(s.getBlindMode()))
                .notes(s.getNotes())
                .startedAt(s.getStartedAt())
                .completedAt(s.getCompletedAt())
                .createdAt(s.getCreatedAt())
                .items(itemDTOs)
                .build();
    }
}
