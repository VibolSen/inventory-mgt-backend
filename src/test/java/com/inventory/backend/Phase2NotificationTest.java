package com.inventory.backend;

import com.inventory.backend.model.Category;
import com.inventory.backend.model.InventoryLot;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.enums.LotStatus;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.InventoryLotRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase2NotificationTest {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private InventoryLotRepository lotRepository;

    @Test
    void proactiveScanGeneratesDeduplicatedAlertsAndMarksRead() {
        Category cat = categoryRepository.save(Category.builder().name("Notif Cat").description("Test").build());
        Product lowProd = productRepository.save(Product.builder()
                .sku("ALERT-LOW-1").name("Critical Seal").unitPrice(new BigDecimal("10.00"))
                .costPrice(new BigDecimal("4.00")).stockQuantity(1).minStockLevel(5).category(cat).build());

        lotRepository.save(InventoryLot.builder()
                .lotNumber("LOT-EXP-ALERT").product(lowProd).quantity(1)
                .expiryDate(LocalDate.now().plusDays(10)).status(LotStatus.EXPIRING_SOON).build());

        int firstRun = notificationService.runProactiveAlertScan(30);
        assertTrue(firstRun >= 2);

        // Re-running scan must deduplicate existing unread alerts
        int secondRun = notificationService.runProactiveAlertScan(30);
        assertEquals(0, secondRun);

        assertTrue(notificationService.getUnreadCount() >= 2);
        int cleared = notificationService.markAllRead();
        assertTrue(cleared >= 2);
        assertEquals(0, notificationService.getUnreadCount());
    }
}
