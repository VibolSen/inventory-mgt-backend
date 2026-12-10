package com.inventory.backend.service;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InsufficientStockException;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.*;
import com.inventory.backend.model.enums.AllocationStatus;
import com.inventory.backend.model.enums.TransferStatus;
import com.inventory.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TransferAllocationService {

    private final StockTransferRepository transferRepository;
    private final StockAllocationRepository allocationRepository;
    private final StorageLocationRepository locationRepository;
    private final ProductRepository productRepository;
    private final InventoryBalanceRepository balanceRepository;
    private final WarehouseService warehouseService;

    // ===================== INTER-LOCATION TRANSFERS =====================

    public List<StockTransferDTO> getTransfers(TransferStatus status) {
        List<StockTransfer> list = status != null
                ? transferRepository.findByStatusOrderByCreatedAtDesc(status)
                : transferRepository.findAllByOrderByCreatedAtDesc();
        return list.stream().map(this::toTransferDTO).collect(Collectors.toList());
    }

    @Transactional
    public StockTransferDTO createTransfer(StockTransferRequest request) {
        if (request.getSourceLocationId() == null || request.getDestinationLocationId() == null) {
            throw new InvalidOperationException("Source and destination locations are required.");
        }
        if (request.getSourceLocationId().equals(request.getDestinationLocationId())) {
            throw new InvalidOperationException("Source and destination locations must be different.");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new InvalidOperationException("Transfer must include at least one item.");
        }

        StorageLocation source = locationRepository.findById(request.getSourceLocationId())
                .orElseThrow(() -> new ResourceNotFoundException("Source location not found: " + request.getSourceLocationId()));
        StorageLocation dest = locationRepository.findById(request.getDestinationLocationId())
                .orElseThrow(() -> new ResourceNotFoundException("Destination location not found: " + request.getDestinationLocationId()));

        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String suffix = UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        StockTransfer transfer = StockTransfer.builder()
                .transferNumber("TRF-" + ts + "-" + suffix)
                .sourceLocation(source)
                .destinationLocation(dest)
                .status(TransferStatus.DRAFT)
                .notes(request.getNotes())
                .build();

        for (StockTransferRequest.StockTransferItemRequest itemReq : request.getItems()) {
            if (itemReq.getQuantity() == null || itemReq.getQuantity() <= 0) {
                throw new InvalidOperationException("Transfer item quantity must be greater than zero.");
            }
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + itemReq.getProductId()));
            transfer.addItem(StockTransferItem.builder()
                    .product(product)
                    .quantity(itemReq.getQuantity())
                    .receivedQuantity(0)
                    .build());
        }

        return toTransferDTO(transferRepository.save(transfer));
    }

    @Transactional
    public StockTransferDTO dispatchTransfer(Long transferId) {
        StockTransfer transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new ResourceNotFoundException("Transfer not found: " + transferId));
        if (transfer.getStatus() != TransferStatus.DRAFT) {
            throw new InvalidOperationException("Only DRAFT transfers can be dispatched.");
        }

        for (StockTransferItem item : transfer.getItems()) {
            InventoryBalance srcBal = balanceRepository
                    .findByProductIdAndLocationId(item.getProduct().getId(), transfer.getSourceLocation().getId())
                    .orElseThrow(() -> new InsufficientStockException(
                            "No stock balance found at source bin " + transfer.getSourceLocation().getCode() +
                            " for " + item.getProduct().getSku()));

            if (srcBal.getAvailableToPromiseQty() < item.getQuantity()) {
                throw new InsufficientStockException(
                        "Insufficient available stock at " + transfer.getSourceLocation().getCode() +
                        " for " + item.getProduct().getSku() + ". Available: " + srcBal.getAvailableToPromiseQty() +
                        ", Requested: " + item.getQuantity());
            }

            // Deduct from source on-hand
            srcBal.setOnHandQty(srcBal.getOnHandQty() - item.getQuantity());
            balanceRepository.save(srcBal);

            // Mark as in-transit at destination
            InventoryBalance dstBal = balanceRepository
                    .findByProductIdAndLocationId(item.getProduct().getId(), transfer.getDestinationLocation().getId())
                    .orElseGet(() -> InventoryBalance.builder()
                            .product(item.getProduct())
                            .location(transfer.getDestinationLocation())
                            .onHandQty(0)
                            .reservedQty(0)
                            .inTransitQty(0)
                            .build());
            dstBal.setInTransitQty(dstBal.getInTransitQty() + item.getQuantity());
            balanceRepository.save(dstBal);

            warehouseService.syncProductAggregateStock(item.getProduct());
        }

        transfer.setStatus(TransferStatus.IN_TRANSIT);
        transfer.setDispatchedAt(LocalDateTime.now());
        return toTransferDTO(transferRepository.save(transfer));
    }

    @Transactional
    public StockTransferDTO receiveTransfer(Long transferId) {
        StockTransfer transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new ResourceNotFoundException("Transfer not found: " + transferId));
        if (transfer.getStatus() != TransferStatus.IN_TRANSIT) {
            throw new InvalidOperationException("Only IN_TRANSIT transfers can be received.");
        }

        for (StockTransferItem item : transfer.getItems()) {
            InventoryBalance dstBal = balanceRepository
                    .findByProductIdAndLocationId(item.getProduct().getId(), transfer.getDestinationLocation().getId())
                    .orElseGet(() -> InventoryBalance.builder()
                            .product(item.getProduct())
                            .location(transfer.getDestinationLocation())
                            .onHandQty(0)
                            .reservedQty(0)
                            .inTransitQty(0)
                            .build());

            dstBal.setInTransitQty(Math.max(0, dstBal.getInTransitQty() - item.getQuantity()));
            dstBal.setOnHandQty(dstBal.getOnHandQty() + item.getQuantity());
            balanceRepository.save(dstBal);

            item.setReceivedQuantity(item.getQuantity());
            warehouseService.syncProductAggregateStock(item.getProduct());
        }

        transfer.setStatus(TransferStatus.RECEIVED);
        transfer.setReceivedAt(LocalDateTime.now());
        return toTransferDTO(transferRepository.save(transfer));
    }

    @Transactional
    public StockTransferDTO cancelTransfer(Long transferId) {
        StockTransfer transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new ResourceNotFoundException("Transfer not found: " + transferId));
        if (transfer.getStatus() != TransferStatus.DRAFT) {
            throw new InvalidOperationException("Only DRAFT transfers can be cancelled.");
        }
        transfer.setStatus(TransferStatus.CANCELLED);
        return toTransferDTO(transferRepository.save(transfer));
    }

    // ===================== ORDER ALLOCATIONS / RESERVATIONS =====================

    public List<StockAllocationDTO> getAllocations(AllocationStatus status, Long productId) {
        return allocationRepository.filterAllocations(status, productId).stream()
                .map(this::toAllocationDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public StockAllocationDTO createAllocation(StockAllocationRequest request) {
        if (request.getOrderReference() == null || request.getOrderReference().trim().isEmpty()) {
            throw new InvalidOperationException("Order reference is required.");
        }
        if (request.getProductId() == null || request.getLocationId() == null) {
            throw new InvalidOperationException("Product ID and location ID are required.");
        }
        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new InvalidOperationException("Allocation quantity must be greater than zero.");
        }

        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + request.getProductId()));
        StorageLocation location = locationRepository.findById(request.getLocationId())
                .orElseThrow(() -> new ResourceNotFoundException("Location not found: " + request.getLocationId()));

        InventoryBalance balance = balanceRepository.findByProductIdAndLocationId(product.getId(), location.getId())
                .orElseThrow(() -> new InsufficientStockException(
                        "No stock balance at bin " + location.getCode() + " for " + product.getSku()));

        if (balance.getAvailableToPromiseQty() < request.getQuantity()) {
            throw new InsufficientStockException(
                    "Insufficient Available-to-Promise stock at " + location.getCode() +
                    ". Available: " + balance.getAvailableToPromiseQty() + ", Requested: " + request.getQuantity());
        }

        balance.setReservedQty(balance.getReservedQty() + request.getQuantity());
        balanceRepository.save(balance);

        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String suffix = UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        StockAllocation saved = allocationRepository.save(StockAllocation.builder()
                .allocationNumber("ALC-" + ts + "-" + suffix)
                .orderReference(request.getOrderReference().trim())
                .product(product)
                .location(location)
                .quantity(request.getQuantity())
                .status(AllocationStatus.RESERVED)
                .notes(request.getNotes())
                .build());

        return toAllocationDTO(saved);
    }

    @Transactional
    public StockAllocationDTO fulfillAllocation(Long id) {
        StockAllocation alloc = allocationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Allocation not found: " + id));
        if (alloc.getStatus() != AllocationStatus.RESERVED) {
            throw new InvalidOperationException("Only RESERVED allocations can be fulfilled.");
        }

        InventoryBalance balance = balanceRepository
                .findByProductIdAndLocationId(alloc.getProduct().getId(), alloc.getLocation().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Inventory balance not found for allocation."));

        balance.setReservedQty(Math.max(0, balance.getReservedQty() - alloc.getQuantity()));
        balance.setOnHandQty(Math.max(0, balance.getOnHandQty() - alloc.getQuantity()));
        balanceRepository.save(balance);
        warehouseService.syncProductAggregateStock(alloc.getProduct());

        alloc.setStatus(AllocationStatus.FULFILLED);
        alloc.setResolvedAt(LocalDateTime.now());
        return toAllocationDTO(allocationRepository.save(alloc));
    }

    @Transactional
    public StockAllocationDTO releaseAllocation(Long id) {
        StockAllocation alloc = allocationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Allocation not found: " + id));
        if (alloc.getStatus() != AllocationStatus.RESERVED) {
            throw new InvalidOperationException("Only RESERVED allocations can be released.");
        }

        balanceRepository.findByProductIdAndLocationId(alloc.getProduct().getId(), alloc.getLocation().getId())
                .ifPresent(bal -> {
                    bal.setReservedQty(Math.max(0, bal.getReservedQty() - alloc.getQuantity()));
                    balanceRepository.save(bal);
                });

        alloc.setStatus(AllocationStatus.RELEASED);
        alloc.setResolvedAt(LocalDateTime.now());
        return toAllocationDTO(allocationRepository.save(alloc));
    }

    public StockTransferDTO toTransferDTO(StockTransfer t) {
        return StockTransferDTO.builder()
                .id(t.getId())
                .transferNumber(t.getTransferNumber())
                .sourceLocationId(t.getSourceLocation().getId())
                .sourceLocationCode(t.getSourceLocation().getCode())
                .sourceWarehouseName(t.getSourceLocation().getWarehouse().getName())
                .destinationLocationId(t.getDestinationLocation().getId())
                .destinationLocationCode(t.getDestinationLocation().getCode())
                .destinationWarehouseName(t.getDestinationLocation().getWarehouse().getName())
                .status(t.getStatus())
                .notes(t.getNotes())
                .dispatchedAt(t.getDispatchedAt())
                .receivedAt(t.getReceivedAt())
                .items(t.getItems().stream()
                        .map(i -> StockTransferItemDTO.builder()
                                .id(i.getId())
                                .productId(i.getProduct().getId())
                                .productSku(i.getProduct().getSku())
                                .productName(i.getProduct().getName())
                                .quantity(i.getQuantity())
                                .receivedQuantity(i.getReceivedQuantity())
                                .build())
                        .collect(Collectors.toList()))
                .createdAt(t.getCreatedAt())
                .build();
    }

    public StockAllocationDTO toAllocationDTO(StockAllocation a) {
        return StockAllocationDTO.builder()
                .id(a.getId())
                .allocationNumber(a.getAllocationNumber())
                .orderReference(a.getOrderReference())
                .productId(a.getProduct().getId())
                .productSku(a.getProduct().getSku())
                .productName(a.getProduct().getName())
                .locationId(a.getLocation().getId())
                .locationCode(a.getLocation().getCode())
                .warehouseName(a.getLocation().getWarehouse().getName())
                .quantity(a.getQuantity())
                .status(a.getStatus())
                .notes(a.getNotes())
                .resolvedAt(a.getResolvedAt())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
