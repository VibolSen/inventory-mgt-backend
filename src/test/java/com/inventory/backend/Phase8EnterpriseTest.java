package com.inventory.backend;

import com.inventory.backend.controller.LabelController;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.SystemSetting;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.service.ExternalAlertDispatcher;
import com.inventory.backend.service.RealtimeEventService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase8EnterpriseTest {

    @Autowired
    private RealtimeEventService realtimeEventService;

    @Autowired
    private ExternalAlertDispatcher externalAlertDispatcher;

    @Autowired
    private LabelController labelController;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    void sseSubscribeExternalAlertDispatchAndZplLabelWork() {
        // 1. SSE subscribe & broadcast
        SseEmitter emitter = realtimeEventService.subscribe();
        assertNotNull(emitter);
        assertTrue(realtimeEventService.getActiveConnections() >= 1);
        realtimeEventService.broadcast("TEST_EVENT", Map.of("ok", true));
        emitter.complete();

        // 2. External alert dispatch dry-run with email configured
        SystemSetting settings = SystemSetting.builder()
                .enableExternalAlerts(true)
                .alertEmailRecipients("ops@example.com")
                .build();
        Map<String, String> res = externalAlertDispatcher.dispatchAlertSync(settings, "QA", "Hello");
        assertTrue(res.get("email").startsWith("QUEUED"));
        assertEquals("NOT_CONFIGURED", res.get("slack"));

        // 3. ZPL thermal label generation
        Category cat = categoryRepository.save(Category.builder().name("Label Cat").description("Test").build());
        Product prod = productRepository.save(Product.builder()
                .sku("ZPL-001").name("Thermal Label Product").barcode("885012345678")
                .unitPrice(new BigDecimal("19.99")).costPrice(new BigDecimal("10.00"))
                .stockQuantity(5).minStockLevel(2).category(cat).build());

        String zpl = labelController.getProductZplLabel(prod.getId()).getBody();
        assertNotNull(zpl);
        assertTrue(zpl.contains("^XA"));
        assertTrue(zpl.contains("ZPL-001"));
        assertTrue(zpl.contains("885012345678"));
        assertTrue(zpl.contains("^XZ"));
    }
}
