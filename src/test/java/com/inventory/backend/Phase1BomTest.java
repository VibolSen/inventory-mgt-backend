package com.inventory.backend;

import com.inventory.backend.dto.BomItemRequest;
import com.inventory.backend.dto.BundleSummaryDTO;
import com.inventory.backend.dto.KitOperationRequest;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.service.BomService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase1BomTest {

    @Autowired
    private BomService bomService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    void bomAssemblyAndDisassemblyLifecycle() {
        Category cat = categoryRepository.save(Category.builder()
                .name("BOM Test Category")
                .description("Kitting test")
                .build());

        Product deskBundle = productRepository.save(Product.builder()
                .sku("KIT-DESK-01")
                .name("Home Office Starter Kit")
                .unitPrice(new BigDecimal("250.00"))
                .costPrice(new BigDecimal("180.00"))
                .stockQuantity(0)
                .minStockLevel(2)
                .category(cat)
                .build());

        Product keyboard = productRepository.save(Product.builder()
                .sku("COMP-KB-01")
                .name("Mechanical Keyboard")
                .unitPrice(new BigDecimal("80.00"))
                .costPrice(new BigDecimal("50.00"))
                .stockQuantity(10)
                .minStockLevel(2)
                .category(cat)
                .build());

        Product cable = productRepository.save(Product.builder()
                .sku("COMP-CBL-01")
                .name("USB-C Cable")
                .unitPrice(new BigDecimal("15.00"))
                .costPrice(new BigDecimal("5.00"))
                .stockQuantity(15)
                .minStockLevel(5)
                .category(cat)
                .build());

        // 1. Define BOM: 1 keyboard + 2 cables per kit
        bomService.upsertBomItem(BomItemRequest.builder()
                .parentProductId(deskBundle.getId())
                .componentProductId(keyboard.getId())
                .quantityRequired(1)
                .build());
        BundleSummaryDTO summary = bomService.upsertBomItem(BomItemRequest.builder()
                .parentProductId(deskBundle.getId())
                .componentProductId(cable.getId())
                .quantityRequired(2)
                .build());

        assertEquals(2, summary.getComponents().size());
        // 10 keyboards -> 10 kits; 15 cables / 2 -> 7 kits => min is 7
        assertEquals(7, summary.getBuildableQuantity());
        assertTrue(productRepository.findById(deskBundle.getId()).orElseThrow().getBundle());

        // 2. Reject over-assembly beyond component stock
        assertThrows(InvalidOperationException.class, () ->
                bomService.assembleBundle(deskBundle.getId(), KitOperationRequest.builder().quantity(8).build()));

        // 3. Assemble 4 kits -> keyboard 10->6, cable 15->7, bundle 0->4
        BundleSummaryDTO afterAssemble = bomService.assembleBundle(
                deskBundle.getId(),
                KitOperationRequest.builder().quantity(4).notes("Wave 1 kitting").build());

        assertEquals(4, afterAssemble.getCurrentBundleStock());
        assertEquals(3, afterAssemble.getBuildableQuantity()); // 7 cables / 2 = 3
        assertEquals(6, productRepository.findById(keyboard.getId()).orElseThrow().getStockQuantity());
        assertEquals(7, productRepository.findById(cable.getId()).orElseThrow().getStockQuantity());

        // 4. Disassemble 1 kit -> keyboard 6->7, cable 7->9, bundle 4->3
        BundleSummaryDTO afterDisassemble = bomService.disassembleBundle(
                deskBundle.getId(),
                KitOperationRequest.builder().quantity(1).notes("Order cancelled").build());

        assertEquals(3, afterDisassemble.getCurrentBundleStock());
        assertEquals(4, afterDisassemble.getBuildableQuantity()); // 9 cables / 2 = 4
        assertEquals(7, productRepository.findById(keyboard.getId()).orElseThrow().getStockQuantity());
        assertEquals(9, productRepository.findById(cable.getId()).orElseThrow().getStockQuantity());
    }
}
