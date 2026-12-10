package com.inventory.backend;

import com.inventory.backend.dto.CycleCountCreateRequest;
import com.inventory.backend.dto.CycleCountSessionDTO;
import com.inventory.backend.dto.CycleCountSubmitRequest;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.enums.CycleCountStatus;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.service.CycleCountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase1CycleCountTest {

    @Autowired
    private CycleCountService cycleCountService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    void blindCycleCountVarianceTriggersRecountAndReconciles() {
        Category cat = categoryRepository.save(Category.builder()
                .name("Cycle Count Category")
                .description("Test")
                .build());

        Product item = productRepository.save(Product.builder()
                .sku("CC-SKU-001")
                .name("Barcode Scanner")
                .unitPrice(new BigDecimal("120.00"))
                .costPrice(new BigDecimal("70.00"))
                .stockQuantity(25)
                .minStockLevel(5)
                .category(cat)
                .build());

        // 1. Schedule blind session
        CycleCountSessionDTO scheduled = cycleCountService.createSession(CycleCountCreateRequest.builder()
                .productIds(List.of(item.getId()))
                .blindMode(true)
                .notes("Weekly blind count")
                .build());

        assertEquals(CycleCountStatus.SCHEDULED, scheduled.getStatus());
        assertEquals(1, scheduled.getItems().size());
        Long itemId = scheduled.getItems().get(0).getId();

        // 2. Blind counter view masks expectedQuantity & variance
        CycleCountSessionDTO blindView = cycleCountService.startSession(scheduled.getId(), true);
        assertEquals(CycleCountStatus.IN_PROGRESS, blindView.getStatus());
        assertNull(blindView.getItems().get(0).getExpectedQuantity());
        assertNull(blindView.getItems().get(0).getVariance());

        // 3. Submit first count with variance (22 vs expected 25 -> triggers RECOUNT_REQUIRED)
        CycleCountSessionDTO afterFirstCount = cycleCountService.submitCount(
                scheduled.getId(),
                CycleCountSubmitRequest.builder()
                        .items(List.of(CycleCountSubmitRequest.ItemCountEntry.builder()
                                .itemId(itemId)
                                .countedQuantity(22)
                                .notes("Counted 22 on shelf")
                                .build()))
                        .build(),
                true);

        assertEquals(CycleCountStatus.RECOUNT_REQUIRED, afterFirstCount.getStatus());
        assertTrue(afterFirstCount.getItems().get(0).isRecountRequired());
        assertNull(afterFirstCount.getItems().get(0).getExpectedQuantity()); // still masked for blind counter

        // 4. Submit recount confirming 23 (variance = -2)
        CycleCountSessionDTO afterRecount = cycleCountService.submitCount(
                scheduled.getId(),
                CycleCountSubmitRequest.builder()
                        .items(List.of(CycleCountSubmitRequest.ItemCountEntry.builder()
                                .itemId(itemId)
                                .countedQuantity(23)
                                .notes("Found 1 more behind pallet")
                                .build()))
                        .build(),
                false);

        assertEquals(CycleCountStatus.RECOUNT_REQUIRED, afterRecount.getStatus());
        assertEquals(-2, afterRecount.getItems().get(0).getVariance());

        // 5. Manager reconciles -> posts CYCLE_COUNT adjustment, stock 25 -> 23, status COMPLETED
        CycleCountSessionDTO reconciled = cycleCountService.reconcileSession(scheduled.getId());
        assertEquals(CycleCountStatus.COMPLETED, reconciled.getStatus());
        assertTrue(reconciled.getItems().get(0).isReconciled());
        assertEquals(23, productRepository.findById(item.getId()).orElseThrow().getStockQuantity());
    }
}
