package com.inventory.backend;

import com.inventory.backend.model.*;
import com.inventory.backend.model.enums.ShipmentStatus;
import com.inventory.backend.repository.*;
import com.inventory.backend.service.ForecastingLandedCostService;
import com.inventory.backend.service.PlatformIntegrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase3ForecastingAndPlatformTest {

    @Autowired
    private ForecastingLandedCostService forecastingService;

    @Autowired
    private PlatformIntegrationService platformService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ShipmentRepository shipmentRepository;

    @Test
    void landedCostForecastImportWebhooksAndOfflineSync() {
        Category cat = categoryRepository.save(Category.builder().name("P3 Cat").description("Test").build());
        Supplier sup = supplierRepository.save(Supplier.builder().name("Euro Vendor").build());
        Product prod = productRepository.save(Product.builder()
                .sku("P3-SKU-01").name("Precision Bearing").unitPrice(new BigDecimal("40.00"))
                .costPrice(new BigDecimal("20.00")).stockQuantity(10).minStockLevel(3)
                .category(cat).supplier(sup).build());

        Shipment po = Shipment.builder()
                .shipmentNumber("PO-LANDED-01").supplier(sup)
                .status(ShipmentStatus.PENDING).totalCost(new BigDecimal("200.00")).build();
        po.addItem(ShipmentItem.builder()
                .product(prod).orderedQuantity(10).unitCost(new BigDecimal("20.00"))
                .itemStatus(ShipmentStatus.PENDING).build());
        po = shipmentRepository.save(po);

        // 1. Multi-currency landed cost (EUR -> USD @ 1.10 + 50 freight + 20 duty + 10 insurance = 80 EUR = 88 USD extra)
        Map<String, Object> landed = forecastingService.calculateAndApplyLandedCost(
                po.getId(), "EUR", new BigDecimal("1.10"),
                new BigDecimal("50.00"), new BigDecimal("20.00"), new BigDecimal("10.00"));
        assertEquals(new BigDecimal("308.00"), landed.get("totalLandedCost")); // 220 + 88

        // 2. Demand forecast returns rows
        assertFalse(forecastingService.getDemandForecast(30).isEmpty());

        // 3. Batch product import & CSV export
        Map<String, Object> imp = platformService.importProductsBatch(List.of(
                Map.of("sku", "IMP-001", "name", "Imported Bolt", "unitPrice", "2.50", "costPrice", "1.00", "stockQuantity", 50)
        ));
        assertEquals(1, imp.get("created"));
        assertTrue(platformService.exportProductsCsv().contains("IMP-001"));

        // 4. Webhook subscription
        WebhookSubscription wh = platformService.createWebhook(WebhookSubscription.builder()
                .name("ERP Sync").targetUrl("https://erp.example.com/hook").eventType("STOCK_CHANGED").build());
        assertNotNull(wh.getId());

        // 5. Offline sync: future timestamp applies, stale timestamp flags conflict
        Map<String, Object> syncRes = platformService.syncOfflineBatch(List.of(
                Map.of("clientEventId", "EV-1", "productId", prod.getId(), "quantityDelta", 5,
                        "clientTimestamp", LocalDateTime.now().plusMinutes(5).toString()),
                Map.of("clientEventId", "EV-OLD", "productId", prod.getId(), "quantityDelta", -2,
                        "clientTimestamp", LocalDateTime.now().minusDays(2).toString())
        ));
        assertEquals(1, syncRes.get("applied"));
        assertEquals(1, syncRes.get("conflicts"));
        assertEquals(15, productRepository.findById(prod.getId()).orElseThrow().getStockQuantity());
    }
}
