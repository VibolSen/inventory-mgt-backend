package com.inventory.backend;

import com.inventory.backend.dto.*;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.enums.LotStatus;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.model.enums.SerialStatus;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.service.TraceabilityService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase1TraceabilityTest {

    @Autowired
    private TraceabilityService traceabilityService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    @DisplayName("Task 1.3: Lot/expiry FEFO tracking and Serial asset warranty + service history")
    void testLotExpiryAndSerialTracking() {
        Category cat = categoryRepository.save(Category.builder().name("Trace Cat " + System.nanoTime()).build());
        Product prod = productRepository.save(Product.builder()
                .sku("TRC-" + System.nanoTime())
                .name("Medical Sensor Kit")
                .unitPrice(BigDecimal.valueOf(120.00))
                .costPrice(BigDecimal.valueOf(65.00))
                .stockQuantity(15)
                .minStockLevel(3)
                .category(cat)
                .status(ProductStatus.ACTIVE)
                .build());

        // 1. Create expiring-soon lot (10 days) & active lot (180 days)
        InventoryLotDTO expLot = traceabilityService.createLot(InventoryLotRequest.builder()
                .lotNumber("LOT-EXP-" + System.nanoTime())
                .batchCode("BATCH-01")
                .productId(prod.getId())
                .quantity(10)
                .manufacturedDate(LocalDate.now().minusMonths(5))
                .expiryDate(LocalDate.now().plusDays(10))
                .build());
        assertEquals(LotStatus.EXPIRING_SOON, expLot.getStatus());
        assertEquals(10L, expLot.getDaysUntilExpiry());

        InventoryLotDTO activeLot = traceabilityService.createLot(InventoryLotRequest.builder()
                .lotNumber("LOT-ACT-" + System.nanoTime())
                .batchCode("BATCH-02")
                .productId(prod.getId())
                .quantity(20)
                .expiryDate(LocalDate.now().plusDays(180))
                .build());
        assertEquals(LotStatus.ACTIVE, activeLot.getStatus());

        // Expiring within 30 days should include expLot and NOT activeLot
        List<InventoryLotDTO> expiring = traceabilityService.getExpiringLots(30);
        assertTrue(expiring.stream().anyMatch(l -> l.getId().equals(expLot.getId())));
        assertFalse(expiring.stream().anyMatch(l -> l.getId().equals(activeLot.getId())));

        // 2. Register serial asset & append service log
        String sn = "SN-MED-" + System.nanoTime();
        SerialAssetDTO asset = traceabilityService.registerSerial(SerialAssetRequest.builder()
                .serialNumber(sn)
                .productId(prod.getId())
                .warrantyStartDate(LocalDate.now())
                .warrantyExpiryDate(LocalDate.now().plusYears(2))
                .notes("Factory sealed")
                .build());
        assertTrue(asset.isUnderWarranty());
        assertEquals(SerialStatus.IN_STOCK, asset.getStatus());

        SerialAssetDTO lookedUp = traceabilityService.lookupBySerialNumber(sn);
        assertEquals(asset.getId(), lookedUp.getId());

        SerialAssetDTO serviced = traceabilityService.addServiceLog(asset.getId(), SerialServiceLogRequest.builder()
                .entry("Calibration verified at QA bench")
                .newStatus(SerialStatus.IN_SERVICE)
                .build());
        assertEquals(SerialStatus.IN_SERVICE, serviced.getStatus());
        assertTrue(serviced.getServiceHistory().contains("Calibration verified"));
    }
}
