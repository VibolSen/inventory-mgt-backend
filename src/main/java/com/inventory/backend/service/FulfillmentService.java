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

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FulfillmentService {

    private final PickListRepository pickListRepository;
    private final ProductRepository productRepository;
    private final InventoryLotRepository lotRepository;
    private final InventoryBalanceRepository balanceRepository;
    private final StockTransactionRepository stockTransactionRepository;
    private final WarehouseService warehouseService;
    private final CurrentUserService currentUserService;
    private final WebhookDispatcherService webhookDispatcherService;

    public List<PickListDTO> getPickLists(PickListStatus status) {
        List<PickList> list = status != null
                ? pickListRepository.findByStatusOrderByCreatedAtDesc(status)
                : pickListRepository.findAllByOrderByCreatedAtDesc();
        return list.stream().map(this::toDTO).collect(Collectors.toList());
    }

    @Transactional
    public PickListDTO createPickList(PickListCreateRequest request) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new InvalidOperationException("Pick list must include at least one item.");
        }

        String policy = (request.getRoutingPolicy() != null && "FIFO".equalsIgnoreCase(request.getRoutingPolicy()))
                ? "FIFO"
                : "FEFO";

        PickList pickList = PickList.builder()
                .pickListNumber("PL-" + System.currentTimeMillis())
                .strategy(request.getStrategy() != null ? request.getStrategy() : PickStrategy.SINGLE)
                .routingPolicy(policy)
                .orderReferences(request.getOrderReferences())
                .status(PickListStatus.OPEN)
                .notes(request.getNotes())
                .build();

        List<PickListItem> generatedItems = new ArrayList<>();

        for (PickListCreateRequest.PickLineRequest line : request.getItems()) {
            if (line.getProductId() == null || line.getRequestedQuantity() == null || line.getRequestedQuantity() <= 0) {
                throw new InvalidOperationException("Each pick line requires a valid productId and positive requestedQuantity.");
            }

            Product product = productRepository.findById(line.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + line.getProductId()));

            if (product.getStockQuantity() < line.getRequestedQuantity()) {
                throw new InvalidOperationException(
                        "Insufficient stock for " + product.getSku()
                                + ": requested " + line.getRequestedQuantity()
                                + ", available " + product.getStockQuantity());
            }

            // Select optimal lot via FEFO or FIFO
            InventoryLot selectedLot = selectOptimalLot(product.getId(), policy);
            StorageLocation selectedLocation = selectedLot != null ? selectedLot.getLocation() : null;

            if (selectedLocation == null) {
                selectedLocation = balanceRepository.findByProductId(product.getId()).stream()
                        .filter(b -> b.getLocation().getType() != LocationType.QUARANTINE && b.getOnHandQty() > 0)
                        .max(Comparator.comparingInt(InventoryBalance::getOnHandQty))
                        .map(InventoryBalance::getLocation)
                        .orElse(null);
            }

            generatedItems.add(PickListItem.builder()
                    .pickList(pickList)
                    .product(product)
                    .location(selectedLocation)
                    .lot(selectedLot)
                    .requestedQuantity(line.getRequestedQuantity())
                    .pickedQuantity(0)
                    .packedVerified(false)
                    .build());
        }

        // Sort pick route by bin location code for efficient warehouse traversal
        generatedItems.sort(Comparator.comparing(
                i -> i.getLocation() != null ? i.getLocation().getCode() : "ZZZZ"));
        for (int idx = 0; idx < generatedItems.size(); idx++) {
            generatedItems.get(idx).setPickOrder(idx + 1);
            pickList.getItems().add(generatedItems.get(idx));
        }

        return toDTO(pickListRepository.save(pickList));
    }

    @Transactional
    public PickListDTO confirmPicks(Long id, PickConfirmRequest request) {
        PickList pickList = findEntity(id);
        if (pickList.getStatus() != PickListStatus.OPEN && pickList.getStatus() != PickListStatus.IN_PROGRESS) {
            throw new InvalidOperationException("Cannot confirm picks in status: " + pickList.getStatus());
        }
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new InvalidOperationException("Pick confirmation entries are required.");
        }

        Map<Long, PickListItem> itemMap = pickList.getItems().stream()
                .collect(Collectors.toMap(PickListItem::getId, i -> i));

        for (PickConfirmRequest.PickedItemEntry entry : request.getItems()) {
            PickListItem item = itemMap.get(entry.getItemId());
            if (item == null) {
                throw new ResourceNotFoundException("Pick list item not found: " + entry.getItemId());
            }
            int picked = entry.getPickedQuantity() != null ? entry.getPickedQuantity() : 0;
            if (picked < 0 || picked > item.getRequestedQuantity()) {
                throw new InvalidOperationException(
                        "Picked quantity must be between 0 and requested quantity (" + item.getRequestedQuantity() + ").");
            }
            item.setPickedQuantity(picked);
        }

        boolean allPicked = pickList.getItems().stream()
                .allMatch(i -> i.getPickedQuantity() >= i.getRequestedQuantity());
        if (allPicked) {
            pickList.setStatus(PickListStatus.PICKED);
            pickList.setPickedAt(LocalDateTime.now());
        } else {
            pickList.setStatus(PickListStatus.IN_PROGRESS);
        }

        return toDTO(pickListRepository.save(pickList));
    }

    @Transactional
    public PickListDTO verifyPackScan(Long id, PackVerifyRequest request) {
        PickList pickList = findEntity(id);
        if (pickList.getStatus() != PickListStatus.PICKED && pickList.getStatus() != PickListStatus.IN_PROGRESS) {
            throw new InvalidOperationException("Pick list must be PICKED before pack verification.");
        }

        PickListItem matched = null;
        if (request != null && request.getItemId() != null) {
            matched = pickList.getItems().stream()
                    .filter(i -> i.getId().equals(request.getItemId()))
                    .findFirst()
                    .orElse(null);
        } else if (request != null && request.getBarcodeOrSku() != null && !request.getBarcodeOrSku().isBlank()) {
            String code = request.getBarcodeOrSku().trim();
            matched = pickList.getItems().stream()
                    .filter(i -> !Boolean.TRUE.equals(i.getPackedVerified()))
                    .filter(i -> code.equalsIgnoreCase(i.getProduct().getSku())
                            || (i.getProduct().getBarcode() != null && code.equalsIgnoreCase(i.getProduct().getBarcode())))
                    .findFirst()
                    .orElse(null);
        }

        if (matched == null) {
            throw new InvalidOperationException("Scanned barcode/SKU does not match an unverified item on this pick list.");
        }

        matched.setPackedVerified(true);

        boolean allVerified = pickList.getItems().stream().allMatch(i -> Boolean.TRUE.equals(i.getPackedVerified()));
        if (allVerified) {
            pickList.setStatus(PickListStatus.PACKED);
            pickList.setPackedAt(LocalDateTime.now());
        }

        return toDTO(pickListRepository.save(pickList));
    }

    @Transactional
    public PickListDTO shipPickList(Long id, ShipPickListRequest request) {
        PickList pickList = findEntity(id);
        if (pickList.getStatus() != PickListStatus.PACKED && pickList.getStatus() != PickListStatus.PICKED) {
            throw new InvalidOperationException("Pick list must be PICKED or PACKED before shipping.");
        }

        for (PickListItem item : pickList.getItems()) {
            int qty = item.getPickedQuantity() > 0 ? item.getPickedQuantity() : item.getRequestedQuantity();
            Product product = item.getProduct();
            if (product.getStockQuantity() < qty) {
                throw new InvalidOperationException("Insufficient stock to ship " + product.getSku());
            }

            int before = product.getStockQuantity();
            product.setStockQuantity(before - qty);
            productRepository.save(product);

            if (item.getLocation() != null) {
                balanceRepository.findByProductIdAndLocationId(product.getId(), item.getLocation().getId())
                        .ifPresent(bal -> {
                            if (bal.getOnHandQty() >= qty) {
                                warehouseService.adjustBalance(product.getId(), item.getLocation().getId(), -qty);
                            }
                        });
            }

            if (item.getLot() != null) {
                InventoryLot lot = item.getLot();
                int remaining = Math.max(0, (lot.getQuantity() != null ? lot.getQuantity() : 0) - qty);
                lot.setQuantity(remaining);
                if (remaining == 0) {
                    lot.setStatus(LotStatus.DEPLETED);
                }
                lotRepository.save(lot);
            }

            stockTransactionRepository.save(StockTransaction.builder()
                    .product(product)
                    .user(currentUserService.getCurrentUser())
                    .type(TransactionType.ADJUSTMENT)
                    .beforeBalance(before)
                    .quantityChanged(-qty)
                    .balanceAfter(product.getStockQuantity())
                    .reasonCode(AdjustmentReasonCode.OTHER)
                    .approvalStatus(ApprovalStatus.APPROVED)
                    .referenceType("OUTBOUND_FULFILLMENT")
                    .referenceId(pickList.getPickListNumber())
                    .notes("Shipped via " + (request != null && request.getCarrierName() != null ? request.getCarrierName() : "Carrier")
                            + (request != null && request.getTrackingNumber() != null ? " #" + request.getTrackingNumber() : ""))
                    .build());
        }

        if (request != null) {
            pickList.setCarrierName(request.getCarrierName());
            pickList.setTrackingNumber(request.getTrackingNumber());
            pickList.setShippingLabelRef(request.getShippingLabelRef());
        }
        pickList.setStatus(PickListStatus.SHIPPED);
        pickList.setShippedAt(LocalDateTime.now());

        PickListDTO dto = toDTO(pickListRepository.save(pickList));
        webhookDispatcherService.dispatchEvent("ORDER_SHIPPED", dto);
        return dto;
    }

    @Transactional
    public PickListDTO cancelPickList(Long id) {
        PickList pickList = findEntity(id);
        if (pickList.getStatus() == PickListStatus.SHIPPED) {
            throw new InvalidOperationException("Cannot cancel a SHIPPED pick list.");
        }
        pickList.setStatus(PickListStatus.CANCELLED);
        return toDTO(pickListRepository.save(pickList));
    }

    private InventoryLot selectOptimalLot(Long productId, String policy) {
        List<InventoryLot> activeLots = lotRepository.findByProductIdOrderByExpiryDateAsc(productId).stream()
                .filter(l -> l.getQuantity() != null && l.getQuantity() > 0)
                .filter(l -> l.getStatus() != LotStatus.EXPIRED
                        && l.getStatus() != LotStatus.QUARANTINED
                        && l.getStatus() != LotStatus.DEPLETED)
                .collect(Collectors.toList());

        if (activeLots.isEmpty()) return null;

        if ("FIFO".equalsIgnoreCase(policy)) {
            return activeLots.stream()
                    .min(Comparator.comparing(l -> l.getCreatedAt() != null ? l.getCreatedAt() : LocalDateTime.MAX))
                    .orElse(activeLots.get(0));
        }

        // FEFO: earliest expiry date first (nulls last)
        return activeLots.stream()
                .min(Comparator.comparing(
                        InventoryLot::getExpiryDate,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(activeLots.get(0));
    }

    private PickList findEntity(Long id) {
        return pickListRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pick list not found: " + id));
    }

    private PickListDTO toDTO(PickList p) {
        List<PickListItemDTO> items = p.getItems().stream()
                .map(i -> PickListItemDTO.builder()
                        .id(i.getId())
                        .productId(i.getProduct().getId())
                        .productSku(i.getProduct().getSku())
                        .productName(i.getProduct().getName())
                        .productBarcode(i.getProduct().getBarcode())
                        .locationId(i.getLocation() != null ? i.getLocation().getId() : null)
                        .locationCode(i.getLocation() != null ? i.getLocation().getCode() : null)
                        .lotId(i.getLot() != null ? i.getLot().getId() : null)
                        .lotNumber(i.getLot() != null ? i.getLot().getLotNumber() : null)
                        .lotExpiryDate(i.getLot() != null ? i.getLot().getExpiryDate() : null)
                        .requestedQuantity(i.getRequestedQuantity())
                        .pickedQuantity(i.getPickedQuantity())
                        .packedVerified(Boolean.TRUE.equals(i.getPackedVerified()))
                        .pickOrder(i.getPickOrder())
                        .build())
                .collect(Collectors.toList());

        return PickListDTO.builder()
                .id(p.getId())
                .pickListNumber(p.getPickListNumber())
                .strategy(p.getStrategy())
                .routingPolicy(p.getRoutingPolicy())
                .orderReferences(p.getOrderReferences())
                .status(p.getStatus())
                .carrierName(p.getCarrierName())
                .trackingNumber(p.getTrackingNumber())
                .shippingLabelRef(p.getShippingLabelRef())
                .notes(p.getNotes())
                .pickedAt(p.getPickedAt())
                .packedAt(p.getPackedAt())
                .shippedAt(p.getShippedAt())
                .createdAt(p.getCreatedAt())
                .items(items)
                .build();
    }
}
