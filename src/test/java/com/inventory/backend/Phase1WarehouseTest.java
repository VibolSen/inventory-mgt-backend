package com.inventory.backend;

import com.inventory.backend.dto.*;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.enums.LocationType;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.service.WarehouseService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase1WarehouseTest {

    @Autowired
    private WarehouseService warehouseService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    @DisplayName("Task 1.1: Warehouse hierarchy, multi-location stock balances, aggregate sync, and directed putaway")
    void testWarehouseHierarchyBalancesAndPutaway() {
        // 1. Create Warehouse & Bins
        WarehouseDTO wh = warehouseService.createWarehouse(WarehouseRequest.builder()
                .code("WH-TEST-" + System.nanoTime() % 10000)
                .name("Test Distribution Hub")
                .address("Siem Reap")
                .build());
        assertNotNull(wh.getId());

        StorageLocationDTO storageBin1 = warehouseService.createLocation(StorageLocationRequest.builder()
                .warehouseId(wh.getId())
                .zone("Z1")
                .aisle("A1")
                .shelf("S1")
                .bin("B1")
                .type(LocationType.STORAGE)
                .maxCapacity(100)
                .build());
        assertTrue(storageBin1.getCode().contains("Z1-A1-S1-B1"));

        StorageLocationDTO quarantineBin = warehouseService.createLocation(StorageLocationRequest.builder()
                .warehouseId(wh.getId())
                .zone("Q1")
                .bin("B1")
                .type(LocationType.QUARANTINE)
                .maxCapacity(50)
                .build());

        // Barcode lookup
        StorageLocationDTO foundByCode = warehouseService.getLocationByCode(storageBin1.getCode());
        assertEquals(storageBin1.getId(), foundByCode.getId());

        // 2. Create Product & assign multi-location balances
        Category cat = categoryRepository.save(Category.builder().name("WH Cat " + System.nanoTime()).build());
        Product prod = productRepository.save(Product.builder()
                .sku("WH-SKU-" + System.nanoTime())
                .name("Pallet Coffee")
                .unitPrice(BigDecimal.valueOf(15.00))
                .costPrice(BigDecimal.valueOf(8.00))
                .stockQuantity(0)
                .minStockLevel(5)
                .category(cat)
                .status(ProductStatus.ACTIVE)
                .build());

        InventoryBalanceDTO b1 = warehouseService.upsertBalance(InventoryBalanceRequest.builder()
                .productId(prod.getId())
                .locationId(storageBin1.getId())
                .onHandQty(40)
                .reservedQty(10)
                .inTransitQty(5)
                .build());
        assertEquals(30, b1.getAvailableToPromiseQty());

        // Quarantine stock should NOT count toward usable aggregate Product.stockQuantity
        warehouseService.upsertBalance(InventoryBalanceRequest.builder()
                .productId(prod.getId())
                .locationId(quarantineBin.getId())
                .onHandQty(7)
                .reservedQty(0)
                .inTransitQty(0)
                .build());

        Product synced = productRepository.findById(prod.getId()).orElseThrow();
        assertEquals(40, synced.getStockQuantity());

        // 3. Directed putaway should suggest storageBin1 first (same product consolidation + capacity available)
        List<StorageLocationDTO> suggestions = warehouseService.suggestPutawayLocations(prod.getId(), 20);
        assertFalse(suggestions.isEmpty());
        assertEquals(storageBin1.getId(), suggestions.get(0).getId());
    }
}
