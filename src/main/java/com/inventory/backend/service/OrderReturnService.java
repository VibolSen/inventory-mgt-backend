package com.inventory.backend.service;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.*;
import com.inventory.backend.model.enums.*;
import com.inventory.backend.repository.*;
import com.inventory.backend.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderReturnService {

    private final OrderReturnRepository returnRepository;
    private final ProductRepository productRepository;
    private final StorageLocationRepository locationRepository;
    private final StockTransactionRepository stockTransactionRepository;
    private final WarehouseService warehouseService;
    private final CurrentUserService currentUserService;

    public List<OrderReturnDTO> getReturns(OrderReturnStatus status) {
        List<OrderReturn> list = status != null
                ? returnRepository.findByStatusOrderByCreatedAtDesc(status)
                : returnRepository.findAllByOrderByCreatedAtDesc();
        return list.stream().map(this::toDTO).collect(Collectors.toList());
    }

    @Transactional
    public OrderReturnDTO createReturn(OrderReturnCreateRequest request) {
        if (request == null || request.getOrderReference() == null || request.getOrderReference().isBlank()) {
            throw new InvalidOperationException("orderReference is required.");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new InvalidOperationException("Return must contain at least one item.");
        }

        OrderReturn orderReturn = OrderReturn.builder()
                .rmaNumber("RMA-" + System.currentTimeMillis())
                .orderReference(request.getOrderReference().trim())
                .pickListId(request.getPickListId())
                .reason(request.getReason())
                .status(OrderReturnStatus.RECEIVED)
                .notes(request.getNotes())
                .build();

        for (OrderReturnCreateRequest.ReturnLineRequest line : request.getItems()) {
            if (line.getProductId() == null || line.getQuantity() == null || line.getQuantity() <= 0) {
                throw new InvalidOperationException("Each return line requires a valid productId and positive quantity.");
            }
            Product product = productRepository.findById(line.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + line.getProductId()));
            StorageLocation targetLoc = line.getTargetLocationId() != null
                    ? locationRepository.findById(line.getTargetLocationId()).orElse(null)
                    : null;

            orderReturn.getItems().add(OrderReturnItem.builder()
                    .orderReturn(orderReturn)
                    .product(product)
                    .quantity(line.getQuantity())
                    .disposition(line.getDisposition() != null ? line.getDisposition() : ReturnDisposition.PENDING_INSPECTION)
                    .targetLocation(targetLoc)
                    .inspectionNotes(line.getInspectionNotes())
                    .build());
        }

        return toDTO(returnRepository.save(orderReturn));
    }

    @Transactional
    public OrderReturnDTO processReturn(Long id, OrderReturnProcessRequest request) {
        OrderReturn orderReturn = returnRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order return not found: " + id));

        if (orderReturn.getStatus() == OrderReturnStatus.PROCESSED || orderReturn.getStatus() == OrderReturnStatus.CANCELLED) {
            throw new InvalidOperationException("Order return is already finalized: " + orderReturn.getStatus());
        }

        if (request != null && request.getItems() != null) {
            Map<Long, OrderReturnItem> itemMap = orderReturn.getItems().stream()
                    .collect(Collectors.toMap(OrderReturnItem::getId, i -> i));

            for (OrderReturnProcessRequest.DispositionDecision decision : request.getItems()) {
                OrderReturnItem item = itemMap.get(decision.getItemId());
                if (item == null) {
                    throw new ResourceNotFoundException("Return item not found: " + decision.getItemId());
                }
                if (decision.getDisposition() != null) {
                    item.setDisposition(decision.getDisposition());
                }
                if (decision.getTargetLocationId() != null) {
                    item.setTargetLocation(locationRepository.findById(decision.getTargetLocationId()).orElse(null));
                }
                if (decision.getInspectionNotes() != null) {
                    item.setInspectionNotes(decision.getInspectionNotes());
                }
            }
        }

        StorageLocation defaultQuarantine = locationRepository
                .findByTypeAndActiveTrueOrderByCodeAsc(LocationType.QUARANTINE)
                .stream()
                .findFirst()
                .orElse(null);

        for (OrderReturnItem item : orderReturn.getItems()) {
            if (item.getDisposition() == ReturnDisposition.PENDING_INSPECTION) {
                throw new InvalidOperationException(
                        "Item " + item.getProduct().getSku() + " must be assigned a disposition (RESTOCK, QUARANTINE, or WRITE_OFF).");
            }

            Product product = item.getProduct();
            int qty = item.getQuantity();
            int before = product.getStockQuantity() != null ? product.getStockQuantity() : 0;

            switch (item.getDisposition()) {
                case RESTOCK -> {
                    product.setStockQuantity(before + qty);
                    productRepository.save(product);
                    if (item.getTargetLocation() != null) {
                        warehouseService.adjustBalance(product.getId(), item.getTargetLocation().getId(), qty);
                    }
                    stockTransactionRepository.save(StockTransaction.builder()
                            .product(product)
                            .user(currentUserService.getCurrentUser())
                            .type(TransactionType.RETURN)
                            .beforeBalance(before)
                            .quantityChanged(qty)
                            .balanceAfter(product.getStockQuantity())
                            .reasonCode(AdjustmentReasonCode.OTHER)
                            .approvalStatus(ApprovalStatus.APPROVED)
                            .referenceType("ORDER_RETURN_RESTOCK")
                            .referenceId(orderReturn.getRmaNumber())
                            .notes("Restocked from return " + orderReturn.getRmaNumber() + " (" + orderReturn.getOrderReference() + ")")
                            .build());
                }
                case QUARANTINE -> {
                    StorageLocation qLoc = item.getTargetLocation() != null ? item.getTargetLocation() : defaultQuarantine;
                    if (qLoc != null) {
                        item.setTargetLocation(qLoc);
                        warehouseService.adjustBalance(product.getId(), qLoc.getId(), qty);
                    }
                    stockTransactionRepository.save(StockTransaction.builder()
                            .product(product)
                            .user(currentUserService.getCurrentUser())
                            .type(TransactionType.RETURN)
                            .beforeBalance(before)
                            .quantityChanged(0)
                            .balanceAfter(before)
                            .reasonCode(AdjustmentReasonCode.DAMAGE)
                            .approvalStatus(ApprovalStatus.APPROVED)
                            .referenceType("ORDER_RETURN_QUARANTINE")
                            .referenceId(orderReturn.getRmaNumber())
                            .notes("Quarantined " + qty + " unit(s) from " + orderReturn.getRmaNumber()
                                    + (qLoc != null ? " at " + qLoc.getCode() : ""))
                            .build());
                }
                case WRITE_OFF -> {
                    BigDecimal loss = (product.getCostPrice() != null ? product.getCostPrice() : BigDecimal.ZERO)
                            .multiply(BigDecimal.valueOf(qty));
                    stockTransactionRepository.save(StockTransaction.builder()
                            .product(product)
                            .user(currentUserService.getCurrentUser())
                            .type(TransactionType.DAMAGE)
                            .beforeBalance(before)
                            .quantityChanged(0)
                            .balanceAfter(before)
                            .reasonCode(AdjustmentReasonCode.DAMAGE)
                            .financialImpact(loss)
                            .approvalStatus(ApprovalStatus.APPROVED)
                            .referenceType("ORDER_RETURN_WRITEOFF")
                            .referenceId(orderReturn.getRmaNumber())
                            .notes("Written off " + qty + " returned unit(s) from " + orderReturn.getRmaNumber())
                            .build());
                }
                default -> { }
            }
        }

        orderReturn.setStatus(OrderReturnStatus.PROCESSED);
        orderReturn.setProcessedAt(LocalDateTime.now());
        return toDTO(returnRepository.save(orderReturn));
    }

    private OrderReturnDTO toDTO(OrderReturn r) {
        List<OrderReturnItemDTO> items = r.getItems().stream()
                .map(i -> OrderReturnItemDTO.builder()
                        .id(i.getId())
                        .productId(i.getProduct().getId())
                        .productSku(i.getProduct().getSku())
                        .productName(i.getProduct().getName())
                        .quantity(i.getQuantity())
                        .disposition(i.getDisposition())
                        .targetLocationId(i.getTargetLocation() != null ? i.getTargetLocation().getId() : null)
                        .targetLocationCode(i.getTargetLocation() != null ? i.getTargetLocation().getCode() : null)
                        .inspectionNotes(i.getInspectionNotes())
                        .build())
                .collect(Collectors.toList());

        return OrderReturnDTO.builder()
                .id(r.getId())
                .rmaNumber(r.getRmaNumber())
                .orderReference(r.getOrderReference())
                .pickListId(r.getPickListId())
                .reason(r.getReason())
                .status(r.getStatus())
                .notes(r.getNotes())
                .processedAt(r.getProcessedAt())
                .createdAt(r.getCreatedAt())
                .items(items)
                .build();
    }
}
