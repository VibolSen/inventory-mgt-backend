package com.inventory.backend.service;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.Shipment;
import com.inventory.backend.model.ShipmentItem;
import com.inventory.backend.model.ShipmentReceipt;
import com.inventory.backend.model.Supplier;
import com.inventory.backend.model.enums.ShipmentStatus;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.ShipmentReceiptRepository;
import com.inventory.backend.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShipmentService {

    private final ShipmentRepository shipmentRepository;
    private final ShipmentReceiptRepository shipmentReceiptRepository;
    private final SupplierService supplierService;
    private final ProductRepository productRepository;
    private final StockService stockService;

    public List<ShipmentDTO> searchShipments(ShipmentStatus status, Long supplierId, String query) {
        String cleanQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        return shipmentRepository.searchShipments(status, supplierId, cleanQuery).stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public ShipmentDTO getShipmentById(Long id) {
        Shipment shipment = shipmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found with ID: " + id));
        return toDTO(shipment);
    }

    @Transactional
    public ShipmentDTO createShipment(ShipmentCreateRequest request) {
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new InvalidOperationException("Shipment must contain at least one item.");
        }

        Supplier supplier = supplierService.findEntityById(request.getSupplierId());

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String randomSuffix = UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String shipmentNumber = "SHP-" + timestamp + "-" + randomSuffix;

        Shipment shipment = Shipment.builder()
                .shipmentNumber(shipmentNumber)
                .supplier(supplier)
                .trackingNumber(request.getTrackingNumber())
                .expectedDate(request.getExpectedDate())
                .notes(request.getNotes())
                .status(ShipmentStatus.PENDING)
                .build();

        BigDecimal totalCost = BigDecimal.ZERO;

        for (ShipmentItemRequest itemReq : request.getItems()) {
            if (itemReq.getOrderedQuantity() == null || itemReq.getOrderedQuantity() <= 0) {
                throw new InvalidOperationException("Ordered quantity must be greater than zero.");
            }

            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + itemReq.getProductId()));

            BigDecimal unitCost = itemReq.getUnitCost() != null ? itemReq.getUnitCost() : product.getCostPrice();
            BigDecimal itemTotalCost = unitCost.multiply(BigDecimal.valueOf(itemReq.getOrderedQuantity()));
            totalCost = totalCost.add(itemTotalCost);

            ShipmentItem item = ShipmentItem.builder()
                    .product(product)
                    .orderedQuantity(itemReq.getOrderedQuantity())
                    .receivedQuantity(0)
                    .damagedQuantity(0)
                    .unitCost(unitCost)
                    .itemStatus(ShipmentStatus.PENDING)
                    .notes(itemReq.getNotes())
                    .build();

            shipment.addItem(item);
        }

        shipment.setTotalCost(totalCost);
        Shipment saved = shipmentRepository.save(shipment);
        return toDTO(saved);
    }

    /**
     * Dedicated Delivery Check-In Workflow (supports cumulative partial & split deliveries):
     * Inspects delivered goods, accumulates received/damaged quantities across deliveries,
     * logs individual ShipmentReceipt history, updates cost price, and increments product stock in real time.
     */
    @Transactional
    public ShipmentDTO checkInDelivery(Long shipmentId, ShipmentCheckInRequest request) {
        Shipment shipment = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found with ID: " + shipmentId));

        if (shipment.getStatus() == ShipmentStatus.FULLY_RECEIVED) {
            throw new InvalidOperationException("This shipment has already been fully checked in.");
        }

        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new InvalidOperationException("Check-in request must include at least one item.");
        }

        for (ShipmentCheckInItemRequest itemReq : request.getItems()) {
            ShipmentItem item = shipment.getItems().stream()
                    .filter(i -> i.getId().equals(itemReq.getItemId()))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Shipment item not found with ID: " + itemReq.getItemId()));

            int deltaReceived = itemReq.getReceivedQuantity() != null ? itemReq.getReceivedQuantity() : 0;
            int deltaDamaged = itemReq.getDamagedQuantity() != null ? itemReq.getDamagedQuantity() : 0;

            if (deltaReceived < 0 || deltaDamaged < 0) {
                throw new InvalidOperationException("Quantities cannot be negative.");
            }

            int existingReceived = item.getReceivedQuantity() != null ? item.getReceivedQuantity() : 0;
            int existingDamaged = item.getDamagedQuantity() != null ? item.getDamagedQuantity() : 0;
            int newTotalReceived = existingReceived + deltaReceived;
            int newTotalDamaged = existingDamaged + deltaDamaged;

            item.setReceivedQuantity(newTotalReceived);
            item.setDamagedQuantity(newTotalDamaged);
            if (itemReq.getNotes() != null && !itemReq.getNotes().trim().isEmpty()) {
                item.setNotes(item.getNotes() != null && !item.getNotes().isEmpty()
                        ? (item.getNotes() + " | " + itemReq.getNotes().trim())
                        : itemReq.getNotes().trim());
            }

            Product product = item.getProduct();

            // Update cost price if new unit cost is provided
            if (itemReq.getUnitCost() != null && itemReq.getUnitCost().compareTo(BigDecimal.ZERO) > 0) {
                item.setUnitCost(itemReq.getUnitCost());
                product.setCostPrice(itemReq.getUnitCost());
                productRepository.save(product);
            }

            // Record receipt event for audit & partial delivery history
            if (deltaReceived > 0 || deltaDamaged > 0) {
                ShipmentReceipt receipt = ShipmentReceipt.builder()
                        .shipment(shipment)
                        .shipmentItem(item)
                        .product(product)
                        .receivedQuantity(deltaReceived)
                        .damagedQuantity(deltaDamaged)
                        .unitCost(item.getUnitCost())
                        .notes(itemReq.getNotes())
                        .build();
                shipmentReceiptRepository.save(receipt);
            }

            // Real-Time Stock Increment for good received units in this delivery
            if (deltaReceived > 0) {
                stockService.incrementStock(
                        product,
                        deltaReceived,
                        "SHIPMENT_RECEIVING",
                        shipment.getShipmentNumber(),
                        "Delivery Check-In: " + shipment.getShipmentNumber() + " (" + deltaReceived + "x " + product.getName() + ")"
                );
            }

            // Audit record for damaged goods in this delivery
            if (deltaDamaged > 0) {
                stockService.recordDamagedStock(
                        product,
                        deltaDamaged,
                        "SHIPMENT_DAMAGE",
                        shipment.getShipmentNumber(),
                        "Damaged during delivery for " + shipment.getShipmentNumber() + " (" + deltaDamaged + " damaged)"
                );
            }

            // Determine cumulative item status
            if (newTotalDamaged > 0) {
                item.setItemStatus(ShipmentStatus.DAMAGED);
            } else if (newTotalReceived >= item.getOrderedQuantity()) {
                item.setItemStatus(ShipmentStatus.FULLY_RECEIVED);
            } else if (newTotalReceived > 0) {
                item.setItemStatus(ShipmentStatus.PARTIALLY_RECEIVED);
            } else {
                item.setItemStatus(ShipmentStatus.PENDING);
            }
        }

        // Determine overall shipment status across ALL items in the shipment
        boolean anyDamaged = false;
        boolean allFullyReceived = true;
        boolean anyReceived = false;

        for (ShipmentItem item : shipment.getItems()) {
            int rec = item.getReceivedQuantity() != null ? item.getReceivedQuantity() : 0;
            int dmg = item.getDamagedQuantity() != null ? item.getDamagedQuantity() : 0;
            if (dmg > 0) {
                anyDamaged = true;
                allFullyReceived = false;
            }
            if (rec > 0) {
                anyReceived = true;
            }
            if (rec < item.getOrderedQuantity()) {
                allFullyReceived = false;
            }
        }

        if (anyDamaged) {
            shipment.setStatus(ShipmentStatus.DAMAGED);
        } else if (allFullyReceived && anyReceived) {
            shipment.setStatus(ShipmentStatus.FULLY_RECEIVED);
        } else if (anyReceived) {
            shipment.setStatus(ShipmentStatus.PARTIALLY_RECEIVED);
        }

        if (request.getNotes() != null && !request.getNotes().trim().isEmpty()) {
            shipment.setNotes(shipment.getNotes() != null ?
                    (shipment.getNotes() + " | " + request.getNotes()) : request.getNotes());
        }

        shipment.setReceivedDate(LocalDateTime.now());
        Shipment updated = shipmentRepository.save(shipment);
        return toDTO(updated);
    }

    public ShipmentDTO toDTO(Shipment s) {
        int totalOrdered = 0;
        int totalReceived = 0;
        int totalDamaged = 0;
        int totalRemaining = 0;

        List<ShipmentItemDTO> items = s.getItems().stream().map(i -> {
            int ordered = i.getOrderedQuantity() != null ? i.getOrderedQuantity() : 0;
            int received = i.getReceivedQuantity() != null ? i.getReceivedQuantity() : 0;
            int damaged = i.getDamagedQuantity() != null ? i.getDamagedQuantity() : 0;
            int remaining = Math.max(0, ordered - received - damaged);

            return ShipmentItemDTO.builder()
                    .id(i.getId())
                    .productId(i.getProduct().getId())
                    .productName(i.getProduct().getName())
                    .productSku(i.getProduct().getSku())
                    .orderedQuantity(ordered)
                    .receivedQuantity(received)
                    .damagedQuantity(damaged)
                    .remainingQuantity(remaining)
                    .unitCost(i.getUnitCost())
                    .itemStatus(i.getItemStatus())
                    .notes(i.getNotes())
                    .build();
        }).collect(Collectors.toList());

        for (ShipmentItemDTO i : items) {
            totalOrdered += i.getOrderedQuantity();
            totalReceived += i.getReceivedQuantity();
            totalDamaged += i.getDamagedQuantity();
            totalRemaining += i.getRemainingQuantity();
        }

        List<ShipmentReceiptDTO> receipts = s.getId() != null
                ? shipmentReceiptRepository.findByShipmentIdOrderByReceivedAtDesc(s.getId()).stream()
                        .map(r -> ShipmentReceiptDTO.builder()
                                .id(r.getId())
                                .shipmentItemId(r.getShipmentItem().getId())
                                .productId(r.getProduct().getId())
                                .productName(r.getProduct().getName())
                                .productSku(r.getProduct().getSku())
                                .receivedQuantity(r.getReceivedQuantity())
                                .damagedQuantity(r.getDamagedQuantity())
                                .unitCost(r.getUnitCost())
                                .notes(r.getNotes())
                                .receivedAt(r.getReceivedAt())
                                .build())
                        .collect(Collectors.toList())
                : List.of();

        return ShipmentDTO.builder()
                .id(s.getId())
                .shipmentNumber(s.getShipmentNumber())
                .supplierId(s.getSupplier().getId())
                .supplierName(s.getSupplier().getName())
                .trackingNumber(s.getTrackingNumber())
                .userId(s.getUser() != null ? s.getUser().getId() : null)
                .userName(s.getUser() != null ? s.getUser().getFullName() : null)
                .status(s.getStatus())
                .totalCost(s.getTotalCost())
                .expectedDate(s.getExpectedDate())
                .receivedDate(s.getReceivedDate())
                .notes(s.getNotes())
                .totalOrderedQuantity(totalOrdered)
                .totalReceivedQuantity(totalReceived)
                .totalDamagedQuantity(totalDamaged)
                .totalRemainingQuantity(totalRemaining)
                .items(items)
                .receipts(receipts)
                .createdAt(s.getCreatedAt())
                .build();
    }
}
