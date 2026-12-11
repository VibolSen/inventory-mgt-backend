package com.inventory.backend.service;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.InventoryBalance;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.StorageLocation;
import com.inventory.backend.model.Warehouse;
import com.inventory.backend.model.enums.LocationType;
import com.inventory.backend.repository.InventoryBalanceRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.StorageLocationRepository;
import com.inventory.backend.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;
    private final StorageLocationRepository locationRepository;
    private final InventoryBalanceRepository balanceRepository;
    private final ProductRepository productRepository;

    // ===================== WAREHOUSES =====================

    public List<WarehouseDTO> getAllWarehouses() {
        return warehouseRepository.findAll().stream()
                .map(this::toWarehouseDTO)
                .collect(Collectors.toList());
    }

    public WarehouseDTO getWarehouseById(Long id) {
        return toWarehouseDTO(findWarehouseEntity(id));
    }

    public Warehouse findWarehouseEntity(Long id) {
        return warehouseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with ID: " + id));
    }

    @Transactional
    public WarehouseDTO createWarehouse(WarehouseRequest request) {
        if (request.getCode() == null || request.getCode().trim().isEmpty()) {
            throw new InvalidOperationException("Warehouse code is required.");
        }
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            throw new InvalidOperationException("Warehouse name is required.");
        }
        String cleanCode = request.getCode().trim().toUpperCase();
        if (warehouseRepository.existsByCodeIgnoreCase(cleanCode)) {
            throw new InvalidOperationException("Warehouse with code '" + cleanCode + "' already exists.");
        }

        Warehouse warehouse = Warehouse.builder()
                .code(cleanCode)
                .name(request.getName().trim())
                .nameKm(request.getNameKm() != null && !request.getNameKm().trim().isEmpty() ? request.getNameKm().trim() : null)
                .address(request.getAddress() != null ? request.getAddress().trim() : null)
                .addressKm(request.getAddressKm() != null && !request.getAddressKm().trim().isEmpty() ? request.getAddressKm().trim() : null)
                .phone(request.getPhone() != null ? request.getPhone().trim() : null)
                .active(request.getActive() != null ? request.getActive() : true)
                .build();

        return toWarehouseDTO(warehouseRepository.save(warehouse));
    }

    @Transactional
    public WarehouseDTO updateWarehouse(Long id, WarehouseRequest request) {
        Warehouse warehouse = findWarehouseEntity(id);
        if (request.getCode() != null && !request.getCode().trim().isEmpty()) {
            String cleanCode = request.getCode().trim().toUpperCase();
            if (!cleanCode.equalsIgnoreCase(warehouse.getCode()) && warehouseRepository.existsByCodeIgnoreCase(cleanCode)) {
                throw new InvalidOperationException("Warehouse with code '" + cleanCode + "' already exists.");
            }
            warehouse.setCode(cleanCode);
        }
        if (request.getName() != null && !request.getName().trim().isEmpty()) {
            warehouse.setName(request.getName().trim());
        }
        if (request.getNameKm() != null) {
            warehouse.setNameKm(!request.getNameKm().trim().isEmpty() ? request.getNameKm().trim() : null);
        }
        if (request.getAddress() != null) warehouse.setAddress(request.getAddress().trim());
        if (request.getAddressKm() != null) {
            warehouse.setAddressKm(!request.getAddressKm().trim().isEmpty() ? request.getAddressKm().trim() : null);
        }
        if (request.getPhone() != null) warehouse.setPhone(request.getPhone().trim());
        if (request.getActive() != null) warehouse.setActive(request.getActive());

        return toWarehouseDTO(warehouseRepository.save(warehouse));
    }

    @Transactional
    public void deactivateWarehouse(Long id) {
        Warehouse warehouse = findWarehouseEntity(id);
        warehouse.setActive(false);
        warehouseRepository.save(warehouse);
    }

    // ===================== STORAGE LOCATIONS =====================

    public List<StorageLocationDTO> getAllLocations() {
        return locationRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(this::toLocationDTO)
                .collect(Collectors.toList());
    }

    public List<StorageLocationDTO> getLocationsByWarehouse(Long warehouseId) {
        findWarehouseEntity(warehouseId);
        return locationRepository.findByWarehouseIdOrderByCodeAsc(warehouseId).stream()
                .map(this::toLocationDTO)
                .collect(Collectors.toList());
    }

    public StorageLocationDTO getLocationByCode(String code) {
        StorageLocation loc = locationRepository.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Storage location not found with code: " + code));
        return toLocationDTO(loc);
    }

    @Transactional
    public StorageLocationDTO createLocation(StorageLocationRequest request) {
        if (request.getWarehouseId() == null) {
            throw new InvalidOperationException("Warehouse ID is required.");
        }
        Warehouse warehouse = findWarehouseEntity(request.getWarehouseId());

        String code = request.getCode() != null && !request.getCode().trim().isEmpty()
                ? request.getCode().trim().toUpperCase()
                : buildLocationCode(warehouse.getCode(), request.getZone(), request.getAisle(), request.getShelf(), request.getBin());

        if (locationRepository.existsByCodeIgnoreCase(code)) {
            throw new InvalidOperationException("Storage location with code '" + code + "' already exists.");
        }

        StorageLocation location = StorageLocation.builder()
                .warehouse(warehouse)
                .code(code)
                .zone(request.getZone())
                .aisle(request.getAisle())
                .shelf(request.getShelf())
                .bin(request.getBin())
                .type(request.getType() != null ? request.getType() : LocationType.STORAGE)
                .maxCapacity(request.getMaxCapacity())
                .active(request.getActive() != null ? request.getActive() : true)
                .build();

        return toLocationDTO(locationRepository.save(location));
    }

    @Transactional
    public StorageLocationDTO updateLocation(Long id, StorageLocationRequest request) {
        StorageLocation location = locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Storage location not found with ID: " + id));

        if (request.getZone() != null) location.setZone(request.getZone());
        if (request.getAisle() != null) location.setAisle(request.getAisle());
        if (request.getShelf() != null) location.setShelf(request.getShelf());
        if (request.getBin() != null) location.setBin(request.getBin());
        if (request.getType() != null) location.setType(request.getType());
        if (request.getMaxCapacity() != null) location.setMaxCapacity(request.getMaxCapacity());
        if (request.getActive() != null) location.setActive(request.getActive());
        if (request.getCode() != null && !request.getCode().trim().isEmpty()) {
            String newCode = request.getCode().trim().toUpperCase();
            if (!newCode.equalsIgnoreCase(location.getCode()) && locationRepository.existsByCodeIgnoreCase(newCode)) {
                throw new InvalidOperationException("Storage location with code '" + newCode + "' already exists.");
            }
            location.setCode(newCode);
        }

        return toLocationDTO(locationRepository.save(location));
    }

    @Transactional
    public void deactivateLocation(Long id) {
        StorageLocation location = locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Storage location not found with ID: " + id));
        location.setActive(false);
        locationRepository.save(location);
    }

    /**
     * Directed Putaway Suggestion:
     * Recommends active STORAGE locations that have sufficient remaining capacity for incoming units,
     * prioritizing bins already holding the same product (consolidation) followed by least-occupied bins.
     */
    public List<StorageLocationDTO> suggestPutawayLocations(Long productId, int incomingQty) {
        List<StorageLocation> storageBins = locationRepository.findByTypeAndActiveTrueOrderByCodeAsc(LocationType.STORAGE);

        return storageBins.stream()
                .filter(loc -> {
                    if (loc.getMaxCapacity() == null) return true;
                    int occupancy = calculateOccupancy(loc.getId());
                    return (occupancy + Math.max(0, incomingQty)) <= loc.getMaxCapacity();
                })
                .sorted(Comparator
                        .comparing((StorageLocation loc) -> {
                            if (productId == null) return 1;
                            return balanceRepository.findByProductIdAndLocationId(productId, loc.getId())
                                    .filter(b -> b.getOnHandQty() > 0)
                                    .isPresent() ? 0 : 1;
                        })
                        .thenComparingInt(loc -> calculateOccupancy(loc.getId())))
                .map(this::toLocationDTO)
                .collect(Collectors.toList());
    }

    // ===================== MULTI-LOCATION INVENTORY BALANCES =====================

    public List<InventoryBalanceDTO> getBalances(Long warehouseId, Long locationId, Long productId) {
        return balanceRepository.filterBalances(warehouseId, locationId, productId).stream()
                .map(this::toBalanceDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public InventoryBalanceDTO upsertBalance(InventoryBalanceRequest request) {
        if (request.getProductId() == null || request.getLocationId() == null) {
            throw new InvalidOperationException("Both productId and locationId are required.");
        }

        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + request.getProductId()));
        StorageLocation location = locationRepository.findById(request.getLocationId())
                .orElseThrow(() -> new ResourceNotFoundException("Storage location not found with ID: " + request.getLocationId()));

        int onHand = request.getOnHandQty() != null ? request.getOnHandQty() : 0;
        int reserved = request.getReservedQty() != null ? request.getReservedQty() : 0;
        int inTransit = request.getInTransitQty() != null ? request.getInTransitQty() : 0;

        if (onHand < 0 || reserved < 0 || inTransit < 0) {
            throw new InvalidOperationException("Balance quantities cannot be negative.");
        }
        if (reserved > onHand) {
            throw new InvalidOperationException("Reserved quantity cannot exceed on-hand quantity.");
        }

        InventoryBalance balance = balanceRepository.findByProductIdAndLocationId(product.getId(), location.getId())
                .orElseGet(() -> InventoryBalance.builder()
                        .product(product)
                        .location(location)
                        .build());

        balance.setOnHandQty(onHand);
        balance.setReservedQty(reserved);
        balance.setInTransitQty(inTransit);

        InventoryBalance saved = balanceRepository.save(balance);
        syncProductAggregateStock(product);

        return toBalanceDTO(saved);
    }

    @Transactional
    public void adjustBalance(Long productId, Long locationId, int delta) {
        if (delta == 0) return;
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + productId));
        StorageLocation location = locationRepository.findById(locationId)
                .orElseThrow(() -> new ResourceNotFoundException("Storage location not found with ID: " + locationId));

        InventoryBalance balance = balanceRepository.findByProductIdAndLocationId(productId, locationId)
                .orElseGet(() -> InventoryBalance.builder()
                        .product(product)
                        .location(location)
                        .onHandQty(0)
                        .reservedQty(0)
                        .inTransitQty(0)
                        .build());

        int updated = (balance.getOnHandQty() != null ? balance.getOnHandQty() : 0) + delta;
        if (updated < 0) {
            throw new InvalidOperationException(
                    "Insufficient bin stock at " + location.getCode() + " for SKU " + product.getSku());
        }
        balance.setOnHandQty(updated);
        balanceRepository.save(balance);
    }

    /**
     * Synchronizes Product.stockQuantity as the aggregate on-hand total across all non-quarantine locations.
     */
    @Transactional
    public void syncProductAggregateStock(Product product) {
        List<InventoryBalance> balances = balanceRepository.findByProductId(product.getId());
        if (balances.isEmpty()) return;

        int totalUsableOnHand = balances.stream()
                .filter(b -> b.getLocation().getType() != LocationType.QUARANTINE)
                .mapToInt(b -> b.getOnHandQty() != null ? b.getOnHandQty() : 0)
                .sum();

        product.setStockQuantity(totalUsableOnHand);
        productRepository.save(product);
    }

    private int calculateOccupancy(Long locationId) {
        return balanceRepository.findByLocationId(locationId).stream()
                .mapToInt(b -> b.getOnHandQty() != null ? b.getOnHandQty() : 0)
                .sum();
    }

    private String buildLocationCode(String whCode, String zone, String aisle, String shelf, String bin) {
        StringBuilder sb = new StringBuilder(whCode);
        if (zone != null && !zone.isBlank()) sb.append("-").append(zone.trim().toUpperCase());
        if (aisle != null && !aisle.isBlank()) sb.append("-").append(aisle.trim().toUpperCase());
        if (shelf != null && !shelf.isBlank()) sb.append("-").append(shelf.trim().toUpperCase());
        if (bin != null && !bin.isBlank()) sb.append("-").append(bin.trim().toUpperCase());
        return sb.toString();
    }

    public WarehouseDTO toWarehouseDTO(Warehouse w) {
        return WarehouseDTO.builder()
                .id(w.getId())
                .code(w.getCode())
                .name(w.getName())
                .nameKm(w.getNameKm())
                .address(w.getAddress())
                .addressKm(w.getAddressKm())
                .phone(w.getPhone())
                .active(w.getActive())
                .locationCount(locationRepository.findByWarehouseIdOrderByCodeAsc(w.getId()).size())
                .createdAt(w.getCreatedAt())
                .build();
    }

    public StorageLocationDTO toLocationDTO(StorageLocation l) {
        return StorageLocationDTO.builder()
                .id(l.getId())
                .warehouseId(l.getWarehouse().getId())
                .warehouseCode(l.getWarehouse().getCode())
                .warehouseName(l.getWarehouse().getName())
                .code(l.getCode())
                .zone(l.getZone())
                .aisle(l.getAisle())
                .shelf(l.getShelf())
                .bin(l.getBin())
                .type(l.getType())
                .maxCapacity(l.getMaxCapacity())
                .currentOccupancy(calculateOccupancy(l.getId()))
                .active(l.getActive())
                .build();
    }

    public InventoryBalanceDTO toBalanceDTO(InventoryBalance b) {
        return InventoryBalanceDTO.builder()
                .id(b.getId())
                .productId(b.getProduct().getId())
                .productSku(b.getProduct().getSku())
                .productName(b.getProduct().getName())
                .warehouseId(b.getLocation().getWarehouse().getId())
                .warehouseCode(b.getLocation().getWarehouse().getCode())
                .warehouseName(b.getLocation().getWarehouse().getName())
                .locationId(b.getLocation().getId())
                .locationCode(b.getLocation().getCode())
                .locationType(b.getLocation().getType())
                .onHandQty(b.getOnHandQty())
                .reservedQty(b.getReservedQty())
                .inTransitQty(b.getInTransitQty())
                .availableToPromiseQty(b.getAvailableToPromiseQty())
                .updatedAt(b.getUpdatedAt())
                .build();
    }
}
