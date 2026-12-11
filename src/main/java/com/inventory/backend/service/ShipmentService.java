package com.inventory.backend.service;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.ProductUomConversion;
import com.inventory.backend.model.Shipment;
import com.inventory.backend.model.ShipmentItem;
import com.inventory.backend.model.ShipmentReceipt;
import com.inventory.backend.model.Supplier;
import com.inventory.backend.model.enums.ShipmentStatus;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.ProductUomConversionRepository;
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
    private final ProductUomConversionRepository uomConversionRepository;
    private final UomConversionService uomConversionService;
    private final StockService stockService;
    private final RtvService rtvService;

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

    @Transactional
    public ShipmentDTO cancelShipment(Long shipmentId) {
        Shipment shipment = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found with ID: " + shipmentId));

        if (shipment.getStatus() != ShipmentStatus.PENDING) {
            throw new InvalidOperationException("Only PENDING shipments can be cancelled (current status: " + shipment.getStatus() + ").");
        }

        shipment.setStatus(ShipmentStatus.CANCELLED);
        for (ShipmentItem item : shipment.getItems()) {
            item.setItemStatus(ShipmentStatus.CANCELLED);
        }
        return toDTO(shipmentRepository.save(shipment));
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

            int rawReceived = itemReq.getReceivedQuantity() != null ? itemReq.getReceivedQuantity() : 0;
            int rawDamaged = itemReq.getDamagedQuantity() != null ? itemReq.getDamagedQuantity() : 0;

            if (rawReceived < 0 || rawDamaged < 0) {
                throw new InvalidOperationException("Quantities cannot be negative.");
            }

            Product product = item.getProduct();

            // Automatic UOM conversion (e.g. CASE / PALLET -> base selling units)
            int factor = uomConversionService.resolveConversionFactor(product, itemReq.getReceivedUom());
            int deltaReceived = rawReceived * factor;
            int deltaDamaged = rawDamaged * factor;

            int existingReceived = item.getReceivedQuantity() != null ? item.getReceivedQuantity() : 0;
            int existingDamaged = item.getDamagedQuantity() != null ? item.getDamagedQuantity() : 0;
            int newTotalReceived = existingReceived + deltaReceived;
            int newTotalDamaged = existingDamaged + deltaDamaged;

            // Over-receipt flagging before stock is committed
            if (newTotalReceived > item.getOrderedQuantity() && !Boolean.TRUE.equals(itemReq.getAllowOverReceipt())) {
                int overQty = newTotalReceived - item.getOrderedQuantity();
                throw new InvalidOperationException(
                        "Over-receipt flagged for '" + product.getName() + "' (SKU: " + product.getSku() +
                        "): ordered " + item.getOrderedQuantity() + ", attempting total received " + newTotalReceived +
                        " (+" + overQty + " excess). Set allowOverReceipt=true to override.");
            }

            item.setReceivedQuantity(newTotalReceived);
            item.setDamagedQuantity(newTotalDamaged);
            if (itemReq.getNotes() != null && !itemReq.getNotes().trim().isEmpty()) {
                item.setNotes(item.getNotes() != null && !item.getNotes().isEmpty()
                        ? (item.getNotes() + " | " + itemReq.getNotes().trim())
                        : itemReq.getNotes().trim());
            }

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

            // Audit record & auto-quarantine RTV for damaged goods in this delivery
            if (deltaDamaged > 0) {
                stockService.recordDamagedStock(
                        product,
                        deltaDamaged,
                        "SHIPMENT_DAMAGE",
                        shipment.getShipmentNumber(),
                        "Damaged during delivery for " + shipment.getShipmentNumber() + " (" + deltaDamaged + " damaged)"
                );
                rtvService.quarantineDamagedInbound(shipment, product, deltaDamaged, item.getUnitCost(), itemReq.getNotes());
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

    /**
     * PO Barcode Scan Matching:
     * Matches a scanned product barcode or carton/pallet UOM barcode against a shipment's PO lines,
     * calculates converted base units, and flags over-receipts before stock is committed.
     */
    public PoScanMatchResponse matchScannedBarcode(Long shipmentId, PoScanMatchRequest request) {
        if (request == null || request.getBarcode() == null || request.getBarcode().trim().isEmpty()) {
            throw new InvalidOperationException("Scanned barcode is required.");
        }
        String barcode = request.getBarcode().trim();
        int scanQty = (request.getQuantity() != null && request.getQuantity() > 0) ? request.getQuantity() : 1;

        Shipment shipment = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found with ID: " + shipmentId));

        Product matchedProduct = null;
        String scannedUom = null;
        int factor = 1;

        // 1. Check carton/pallet UOM barcodes first
        ProductUomConversion uomConv = uomConversionRepository.findByBarcodeIgnoreCase(barcode)
                .filter(c -> Boolean.TRUE.equals(c.getActive()))
                .orElse(null);
        if (uomConv != null) {
            matchedProduct = uomConv.getProduct();
            scannedUom = uomConv.getUomName();
            factor = uomConv.getConversionFactor();
        } else {
            // 2. Fallback to base product barcode or SKU
            matchedProduct = productRepository.findByBarcode(barcode)
                    .or(() -> productRepository.findBySkuIgnoreCase(barcode))
                    .orElse(null);
            if (matchedProduct != null) {
                scannedUom = matchedProduct.getUnitOfMeasure();
                factor = 1;
            }
        }

        if (matchedProduct == null) {
            return PoScanMatchResponse.builder()
                    .matched(false)
                    .scannedQuantity(scanQty)
                    .message("Barcode '" + barcode + "' does not match any product or carton UOM in catalog.")
                    .build();
        }

        final Long targetProductId = matchedProduct.getId();
        ShipmentItem poLine = shipment.getItems().stream()
                .filter(i -> i.getProduct().getId().equals(targetProductId))
                .findFirst()
                .orElse(null);

        if (poLine == null) {
            return PoScanMatchResponse.builder()
                    .matched(false)
                    .productId(matchedProduct.getId())
                    .productSku(matchedProduct.getSku())
                    .productName(matchedProduct.getName())
                    .scannedUom(scannedUom)
                    .conversionFactor(factor)
                    .scannedQuantity(scanQty)
                    .convertedBaseQuantity(scanQty * factor)
                    .message("Product '" + matchedProduct.getName() + "' is NOT on shipment " + shipment.getShipmentNumber() + ".")
                    .build();
        }

        int convertedBase = scanQty * factor;
        int alreadyReceived = poLine.getReceivedQuantity() != null ? poLine.getReceivedQuantity() : 0;
        int alreadyDamaged = poLine.getDamagedQuantity() != null ? poLine.getDamagedQuantity() : 0;
        int remaining = Math.max(0, poLine.getOrderedQuantity() - alreadyReceived - alreadyDamaged);
        int projectedTotal = alreadyReceived + convertedBase;
        boolean overReceipt = projectedTotal > poLine.getOrderedQuantity();
        int overQty = overReceipt ? (projectedTotal - poLine.getOrderedQuantity()) : 0;

        String msg = overReceipt
                ? "OVER-RECEIPT WARNING: Scanning " + scanQty + " " + scannedUom + " (" + convertedBase + " " + matchedProduct.getUnitOfMeasure() + ") exceeds ordered qty by " + overQty + "."
                : "Matched PO line: " + scanQty + " " + scannedUom + " = " + convertedBase + " " + matchedProduct.getUnitOfMeasure() + ".";

        return PoScanMatchResponse.builder()
                .matched(true)
                .shipmentItemId(poLine.getId())
                .productId(matchedProduct.getId())
                .productSku(matchedProduct.getSku())
                .productName(matchedProduct.getName())
                .baseUom(matchedProduct.getUnitOfMeasure())
                .scannedUom(scannedUom)
                .conversionFactor(factor)
                .scannedQuantity(scanQty)
                .convertedBaseQuantity(convertedBase)
                .orderedQuantity(poLine.getOrderedQuantity())
                .alreadyReceivedQuantity(alreadyReceived)
                .remainingQuantity(remaining)
                .overReceiptWarning(overReceipt)
                .overReceiptQuantity(overQty)
                .message(msg)
                .build();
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
