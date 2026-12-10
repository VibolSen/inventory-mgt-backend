package com.inventory.backend.service;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.InventoryLot;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.SerialAsset;
import com.inventory.backend.model.StorageLocation;
import com.inventory.backend.model.enums.LotStatus;
import com.inventory.backend.model.enums.SerialStatus;
import com.inventory.backend.repository.InventoryLotRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.SerialAssetRepository;
import com.inventory.backend.repository.StorageLocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TraceabilityService {

    private final InventoryLotRepository lotRepository;
    private final SerialAssetRepository serialRepository;
    private final ProductRepository productRepository;
    private final StorageLocationRepository locationRepository;

    // ===================== LOTS & EXPIRY (FEFO) =====================

    public List<InventoryLotDTO> filterLots(Long productId, Long locationId, LotStatus status, String query) {
        String cleanQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        return lotRepository.filterLots(productId, locationId, status, cleanQuery).stream()
                .map(this::toLotDTO)
                .collect(Collectors.toList());
    }

    public List<InventoryLotDTO> getExpiringLots(int withinDays) {
        LocalDate cutoff = LocalDate.now().plusDays(Math.max(0, withinDays));
        return lotRepository.findExpiringOnOrBefore(cutoff).stream()
                .map(this::toLotDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public InventoryLotDTO createLot(InventoryLotRequest request) {
        if (request.getLotNumber() == null || request.getLotNumber().trim().isEmpty()) {
            throw new InvalidOperationException("Lot number is required.");
        }
        if (request.getProductId() == null) {
            throw new InvalidOperationException("Product ID is required.");
        }
        String cleanLot = request.getLotNumber().trim().toUpperCase();
        if (lotRepository.existsByLotNumberIgnoreCase(cleanLot)) {
            throw new InvalidOperationException("Lot '" + cleanLot + "' already exists.");
        }

        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + request.getProductId()));
        StorageLocation location = request.getLocationId() != null
                ? locationRepository.findById(request.getLocationId())
                        .orElseThrow(() -> new ResourceNotFoundException("Location not found with ID: " + request.getLocationId()))
                : null;

        int qty = request.getQuantity() != null ? request.getQuantity() : 0;
        if (qty < 0) {
            throw new InvalidOperationException("Lot quantity cannot be negative.");
        }

        LotStatus status = request.getStatus() != null
                ? request.getStatus()
                : computeLotStatus(qty, request.getExpiryDate());

        InventoryLot saved = lotRepository.save(InventoryLot.builder()
                .lotNumber(cleanLot)
                .batchCode(request.getBatchCode() != null ? request.getBatchCode().trim().toUpperCase() : null)
                .product(product)
                .location(location)
                .quantity(qty)
                .manufacturedDate(request.getManufacturedDate())
                .expiryDate(request.getExpiryDate())
                .status(status)
                .notes(request.getNotes())
                .build());

        return toLotDTO(saved);
    }

    @Transactional
    public InventoryLotDTO updateLot(Long id, InventoryLotRequest request) {
        InventoryLot lot = lotRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lot not found with ID: " + id));

        if (request.getQuantity() != null) {
            if (request.getQuantity() < 0) throw new InvalidOperationException("Quantity cannot be negative.");
            lot.setQuantity(request.getQuantity());
        }
        if (request.getLocationId() != null) {
            StorageLocation loc = locationRepository.findById(request.getLocationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Location not found with ID: " + request.getLocationId()));
            lot.setLocation(loc);
        }
        if (request.getExpiryDate() != null) lot.setExpiryDate(request.getExpiryDate());
        if (request.getNotes() != null) lot.setNotes(request.getNotes());
        if (request.getStatus() != null) {
            lot.setStatus(request.getStatus());
        } else {
            lot.setStatus(computeLotStatus(lot.getQuantity(), lot.getExpiryDate()));
        }

        return toLotDTO(lotRepository.save(lot));
    }

    // ===================== SERIAL & ASSET TRACKING =====================

    public List<SerialAssetDTO> filterSerials(Long productId, Long locationId, SerialStatus status, String query) {
        String cleanQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        return serialRepository.filterSerials(productId, locationId, status, cleanQuery).stream()
                .map(this::toSerialDTO)
                .collect(Collectors.toList());
    }

    public SerialAssetDTO lookupBySerialNumber(String serialNumber) {
        SerialAsset asset = serialRepository.findBySerialNumberIgnoreCase(serialNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Serial asset not found: " + serialNumber));
        return toSerialDTO(asset);
    }

    @Transactional
    public SerialAssetDTO registerSerial(SerialAssetRequest request) {
        if (request.getSerialNumber() == null || request.getSerialNumber().trim().isEmpty()) {
            throw new InvalidOperationException("Serial number is required.");
        }
        if (request.getProductId() == null) {
            throw new InvalidOperationException("Product ID is required.");
        }
        String cleanSn = request.getSerialNumber().trim().toUpperCase();
        if (serialRepository.existsBySerialNumberIgnoreCase(cleanSn)) {
            throw new InvalidOperationException("Serial number '" + cleanSn + "' is already registered.");
        }

        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + request.getProductId()));
        StorageLocation location = request.getLocationId() != null
                ? locationRepository.findById(request.getLocationId())
                        .orElseThrow(() -> new ResourceNotFoundException("Location not found with ID: " + request.getLocationId()))
                : null;

        SerialAsset saved = serialRepository.save(SerialAsset.builder()
                .serialNumber(cleanSn)
                .product(product)
                .location(location)
                .status(request.getStatus() != null ? request.getStatus() : SerialStatus.IN_STOCK)
                .warrantyStartDate(request.getWarrantyStartDate())
                .warrantyExpiryDate(request.getWarrantyExpiryDate())
                .notes(request.getNotes())
                .build());

        return toSerialDTO(saved);
    }

    @Transactional
    public SerialAssetDTO addServiceLog(Long id, SerialServiceLogRequest request) {
        SerialAsset asset = serialRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Serial asset not found with ID: " + id));

        if (request == null || request.getEntry() == null || request.getEntry().trim().isEmpty()) {
            throw new InvalidOperationException("Service/inspection log entry is required.");
        }

        LocalDate today = LocalDate.now();
        String stamped = "[" + today + "] " + request.getEntry().trim();
        asset.setLastInspectionDate(today);
        asset.setServiceHistory(asset.getServiceHistory() != null && !asset.getServiceHistory().isEmpty()
                ? (stamped + "\n" + asset.getServiceHistory())
                : stamped);

        if (request.getNewStatus() != null) {
            asset.setStatus(request.getNewStatus());
        }
        if (request.getNewLocationId() != null) {
            StorageLocation loc = locationRepository.findById(request.getNewLocationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Location not found with ID: " + request.getNewLocationId()));
            asset.setLocation(loc);
        }

        return toSerialDTO(serialRepository.save(asset));
    }

    private LotStatus computeLotStatus(int qty, LocalDate expiryDate) {
        if (qty <= 0) return LotStatus.DEPLETED;
        if (expiryDate == null) return LotStatus.ACTIVE;
        long days = ChronoUnit.DAYS.between(LocalDate.now(), expiryDate);
        if (days < 0) return LotStatus.EXPIRED;
        if (days <= 30) return LotStatus.EXPIRING_SOON;
        return LotStatus.ACTIVE;
    }

    public InventoryLotDTO toLotDTO(InventoryLot l) {
        Long daysUntil = l.getExpiryDate() != null
                ? ChronoUnit.DAYS.between(LocalDate.now(), l.getExpiryDate())
                : null;
        return InventoryLotDTO.builder()
                .id(l.getId())
                .lotNumber(l.getLotNumber())
                .batchCode(l.getBatchCode())
                .productId(l.getProduct().getId())
                .productSku(l.getProduct().getSku())
                .productName(l.getProduct().getName())
                .locationId(l.getLocation() != null ? l.getLocation().getId() : null)
                .locationCode(l.getLocation() != null ? l.getLocation().getCode() : null)
                .quantity(l.getQuantity())
                .manufacturedDate(l.getManufacturedDate())
                .expiryDate(l.getExpiryDate())
                .daysUntilExpiry(daysUntil)
                .status(l.getStatus())
                .notes(l.getNotes())
                .createdAt(l.getCreatedAt())
                .build();
    }

    public SerialAssetDTO toSerialDTO(SerialAsset s) {
        boolean underWarranty = s.getWarrantyExpiryDate() != null
                && !s.getWarrantyExpiryDate().isBefore(LocalDate.now());
        return SerialAssetDTO.builder()
                .id(s.getId())
                .serialNumber(s.getSerialNumber())
                .productId(s.getProduct().getId())
                .productSku(s.getProduct().getSku())
                .productName(s.getProduct().getName())
                .locationId(s.getLocation() != null ? s.getLocation().getId() : null)
                .locationCode(s.getLocation() != null ? s.getLocation().getCode() : null)
                .status(s.getStatus())
                .warrantyStartDate(s.getWarrantyStartDate())
                .warrantyExpiryDate(s.getWarrantyExpiryDate())
                .underWarranty(underWarranty)
                .lastInspectionDate(s.getLastInspectionDate())
                .serviceHistory(s.getServiceHistory())
                .notes(s.getNotes())
                .createdAt(s.getCreatedAt())
                .build();
    }
}
