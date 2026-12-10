package com.inventory.backend.service;

import com.inventory.backend.dto.ReturnToVendorDTO;
import com.inventory.backend.dto.ReturnToVendorRequest;
import com.inventory.backend.dto.RtvActionRequest;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.*;
import com.inventory.backend.model.enums.LocationType;
import com.inventory.backend.model.enums.RtvStatus;
import com.inventory.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RtvService {

    private final ReturnToVendorRepository rtvRepository;
    private final ShipmentRepository shipmentRepository;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final StorageLocationRepository locationRepository;
    private final InventoryBalanceRepository balanceRepository;
    private final StockService stockService;

    public List<ReturnToVendorDTO> filterRtvs(RtvStatus status, Long supplierId, Long productId, String query) {
        String cleanQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        return rtvRepository.filterRtvs(status, supplierId, productId, cleanQuery).stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public ReturnToVendorDTO createRtv(ReturnToVendorRequest request) {
        if (request.getProductId() == null) {
            throw new InvalidOperationException("Product ID is required.");
        }
        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new InvalidOperationException("Quarantine/RTV quantity must be greater than zero.");
        }

        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + request.getProductId()));

        Shipment shipment = request.getShipmentId() != null
                ? shipmentRepository.findById(request.getShipmentId())
                        .orElseThrow(() -> new ResourceNotFoundException("Shipment not found with ID: " + request.getShipmentId()))
                : null;

        Long supplierId = request.getSupplierId() != null
                ? request.getSupplierId()
                : (shipment != null ? shipment.getSupplier().getId() : (product.getSupplier() != null ? product.getSupplier().getId() : null));
        if (supplierId == null) {
            throw new InvalidOperationException("Supplier ID is required for Return-to-Vendor.");
        }
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with ID: " + supplierId));

        StorageLocation quarantineLoc = resolveQuarantineLocation(request.getQuarantineLocationId());
        BigDecimal unitCost = request.getUnitCost() != null ? request.getUnitCost() : product.getCostPrice();

        return createQuarantineRecord(shipment, supplier, product, quarantineLoc,
                request.getQuantity(), unitCost, request.getReason(), request.getNotes());
    }

    /**
     * Automatically called during Shipment Check-In when damaged units are reported.
     */
    @Transactional
    public ReturnToVendorDTO quarantineDamagedInbound(Shipment shipment, Product product,
                                                      int damagedQty, BigDecimal unitCost, String notes) {
        StorageLocation quarantineLoc = resolveQuarantineLocation(null);
        return createQuarantineRecord(
                shipment,
                shipment.getSupplier(),
                product,
                quarantineLoc,
                damagedQty,
                unitCost != null ? unitCost : product.getCostPrice(),
                "Damaged during inbound delivery (" + shipment.getShipmentNumber() + ")",
                notes
        );
    }

    @Transactional
    public ReturnToVendorDTO authorizeRtv(Long id, RtvActionRequest request) {
        ReturnToVendor rtv = findEntity(id);
        if (rtv.getStatus() != RtvStatus.QUARANTINED) {
            throw new InvalidOperationException("Only QUARANTINED items can be authorized for RTV.");
        }
        rtv.setStatus(RtvStatus.RTV_AUTHORIZED);
        if (request != null && request.getVendorRmaNumber() != null && !request.getVendorRmaNumber().isBlank()) {
            rtv.setVendorRmaNumber(request.getVendorRmaNumber().trim());
        } else if (rtv.getVendorRmaNumber() == null) {
            rtv.setVendorRmaNumber("RMA-" + System.currentTimeMillis() % 100000);
        }
        appendNotes(rtv, request != null ? request.getNotes() : null);
        return toDTO(rtvRepository.save(rtv));
    }

    @Transactional
    public ReturnToVendorDTO shipToVendor(Long id, RtvActionRequest request) {
        ReturnToVendor rtv = findEntity(id);
        if (rtv.getStatus() != RtvStatus.QUARANTINED && rtv.getStatus() != RtvStatus.RTV_AUTHORIZED) {
            throw new InvalidOperationException("Item must be QUARANTINED or RTV_AUTHORIZED before shipping to vendor.");
        }
        deductFromQuarantineBin(rtv);
        rtv.setStatus(RtvStatus.SHIPPED_TO_VENDOR);
        if (request != null && request.getVendorRmaNumber() != null && !request.getVendorRmaNumber().isBlank()) {
            rtv.setVendorRmaNumber(request.getVendorRmaNumber().trim());
        }
        appendNotes(rtv, request != null ? request.getNotes() : null);
        return toDTO(rtvRepository.save(rtv));
    }

    @Transactional
    public ReturnToVendorDTO recordCredit(Long id, RtvActionRequest request) {
        ReturnToVendor rtv = findEntity(id);
        if (rtv.getStatus() == RtvStatus.WRITTEN_OFF || rtv.getStatus() == RtvStatus.CREDITED) {
            throw new InvalidOperationException("RTV is already resolved with status: " + rtv.getStatus());
        }
        if (rtv.getStatus() == RtvStatus.QUARANTINED || rtv.getStatus() == RtvStatus.RTV_AUTHORIZED) {
            deductFromQuarantineBin(rtv);
        }
        rtv.setStatus(RtvStatus.CREDITED);
        rtv.setCreditAmount(request != null && request.getCreditAmount() != null
                ? request.getCreditAmount() : rtv.getTotalValue());
        rtv.setResolvedAt(LocalDateTime.now());
        appendNotes(rtv, request != null ? request.getNotes() : null);
        return toDTO(rtvRepository.save(rtv));
    }

    @Transactional
    public ReturnToVendorDTO writeOff(Long id, RtvActionRequest request) {
        ReturnToVendor rtv = findEntity(id);
        if (rtv.getStatus() == RtvStatus.WRITTEN_OFF || rtv.getStatus() == RtvStatus.CREDITED) {
            throw new InvalidOperationException("RTV is already resolved with status: " + rtv.getStatus());
        }
        if (rtv.getStatus() == RtvStatus.QUARANTINED || rtv.getStatus() == RtvStatus.RTV_AUTHORIZED) {
            deductFromQuarantineBin(rtv);
        }
        rtv.setStatus(RtvStatus.WRITTEN_OFF);
        rtv.setResolvedAt(LocalDateTime.now());
        appendNotes(rtv, request != null ? request.getNotes() : "Formal inventory write-off");

        stockService.recordDamagedStock(
                rtv.getProduct(),
                rtv.getQuantity(),
                "RTV_WRITE_OFF",
                rtv.getRtvNumber(),
                "Write-off for " + rtv.getRtvNumber() + " (" + rtv.getQuantity() + "x " + rtv.getProduct().getName() + ")"
        );

        return toDTO(rtvRepository.save(rtv));
    }

    private ReturnToVendorDTO createQuarantineRecord(Shipment shipment, Supplier supplier, Product product,
                                                     StorageLocation quarantineLoc, int quantity,
                                                     BigDecimal unitCost, String reason, String notes) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String suffix = UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String rtvNumber = "RTV-" + timestamp + "-" + suffix;

        BigDecimal safeCost = unitCost != null ? unitCost : BigDecimal.ZERO;
        BigDecimal totalValue = safeCost.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);

        if (quarantineLoc != null) {
            InventoryBalance bal = balanceRepository.findByProductIdAndLocationId(product.getId(), quarantineLoc.getId())
                    .orElseGet(() -> InventoryBalance.builder()
                            .product(product)
                            .location(quarantineLoc)
                            .onHandQty(0)
                            .reservedQty(0)
                            .inTransitQty(0)
                            .build());
            bal.setOnHandQty(bal.getOnHandQty() + quantity);
            balanceRepository.save(bal);
        }

        ReturnToVendor saved = rtvRepository.save(ReturnToVendor.builder()
                .rtvNumber(rtvNumber)
                .shipment(shipment)
                .supplier(supplier)
                .product(product)
                .quarantineLocation(quarantineLoc)
                .quantity(quantity)
                .unitCost(safeCost)
                .totalValue(totalValue)
                .status(RtvStatus.QUARANTINED)
                .reason(reason != null ? reason : "Damaged goods quarantine")
                .notes(notes)
                .build());

        return toDTO(saved);
    }

    private void deductFromQuarantineBin(ReturnToVendor rtv) {
        if (rtv.getQuarantineLocation() == null) return;
        balanceRepository.findByProductIdAndLocationId(
                rtv.getProduct().getId(), rtv.getQuarantineLocation().getId()
        ).ifPresent(bal -> {
            bal.setOnHandQty(Math.max(0, bal.getOnHandQty() - rtv.getQuantity()));
            balanceRepository.save(bal);
        });
    }

    private StorageLocation resolveQuarantineLocation(Long explicitLocationId) {
        if (explicitLocationId != null) {
            return locationRepository.findById(explicitLocationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Location not found with ID: " + explicitLocationId));
        }
        return locationRepository.findByTypeAndActiveTrueOrderByCodeAsc(LocationType.QUARANTINE)
                .stream()
                .findFirst()
                .orElse(null);
    }

    private ReturnToVendor findEntity(Long id) {
        return rtvRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("RTV record not found with ID: " + id));
    }

    private void appendNotes(ReturnToVendor rtv, String extra) {
        if (extra == null || extra.trim().isEmpty()) return;
        rtv.setNotes(rtv.getNotes() != null && !rtv.getNotes().isEmpty()
                ? (rtv.getNotes() + " | " + extra.trim())
                : extra.trim());
    }

    public ReturnToVendorDTO toDTO(ReturnToVendor r) {
        return ReturnToVendorDTO.builder()
                .id(r.getId())
                .rtvNumber(r.getRtvNumber())
                .shipmentId(r.getShipment() != null ? r.getShipment().getId() : null)
                .shipmentNumber(r.getShipment() != null ? r.getShipment().getShipmentNumber() : null)
                .supplierId(r.getSupplier().getId())
                .supplierName(r.getSupplier().getName())
                .productId(r.getProduct().getId())
                .productSku(r.getProduct().getSku())
                .productName(r.getProduct().getName())
                .quarantineLocationId(r.getQuarantineLocation() != null ? r.getQuarantineLocation().getId() : null)
                .quarantineLocationCode(r.getQuarantineLocation() != null ? r.getQuarantineLocation().getCode() : null)
                .quantity(r.getQuantity())
                .unitCost(r.getUnitCost())
                .totalValue(r.getTotalValue())
                .status(r.getStatus())
                .reason(r.getReason())
                .vendorRmaNumber(r.getVendorRmaNumber())
                .creditAmount(r.getCreditAmount())
                .notes(r.getNotes())
                .resolvedAt(r.getResolvedAt())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
