package com.inventory.backend;

import com.inventory.backend.dto.GenerateDraftPosRequest;
import com.inventory.backend.dto.ReorderSuggestionDTO;
import com.inventory.backend.dto.ReorderThresholdRequest;
import com.inventory.backend.dto.ShipmentDTO;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.Supplier;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.SupplierRepository;
import com.inventory.backend.service.ReorderingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase2ReorderingTest {

    @Autowired
    private ReorderingService reorderingService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Test
    void generatesConsolidatedDraftPosGroupedBySupplier() {
        Category cat = categoryRepository.save(Category.builder()
                .name("Replenishment Cat")
                .description("Test")
                .build());

        Supplier supA = supplierRepository.save(Supplier.builder()
                .name("Vendor Alpha")
                .contactPerson("Alice")
                .build());

        Supplier supB = supplierRepository.save(Supplier.builder()
                .name("Vendor Beta")
                .contactPerson("Bob")
                .build());

        Product p1 = productRepository.save(Product.builder()
                .sku("ROP-A1")
                .name("Thermal Label Roll")
                .unitPrice(new BigDecimal("12.00"))
                .costPrice(new BigDecimal("6.00"))
                .stockQuantity(3)
                .minStockLevel(5)
                .reorderPoint(10)
                .maxStockLevel(50)
                .leadTimeDays(5)
                .category(cat)
                .supplier(supA)
                .build());

        Product p2 = productRepository.save(Product.builder()
                .sku("ROP-A2")
                .name("Packing Tape")
                .unitPrice(new BigDecimal("5.00"))
                .costPrice(new BigDecimal("2.00"))
                .stockQuantity(4)
                .minStockLevel(5)
                .reorderPoint(8)
                .maxStockLevel(40)
                .leadTimeDays(10)
                .category(cat)
                .supplier(supA)
                .build());

        Product p3 = productRepository.save(Product.builder()
                .sku("ROP-B1")
                .name("Cardboard Box")
                .unitPrice(new BigDecimal("3.00"))
                .costPrice(new BigDecimal("1.50"))
                .stockQuantity(2)
                .minStockLevel(10)
                .reorderPoint(15)
                .maxStockLevel(100)
                .leadTimeDays(4)
                .category(cat)
                .supplier(supB)
                .build());

        // 1. Update threshold test
        reorderingService.updateThresholds(p1.getId(), ReorderThresholdRequest.builder()
                .reorderPoint(12)
                .maxStockLevel(60)
                .leadTimeDays(6)
                .build());

        // 2. Verify suggestions include p1, p2, p3 with expected suggested quantities
        List<ReorderSuggestionDTO> suggestions = reorderingService.getReorderSuggestions();
        ReorderSuggestionDTO s1 = suggestions.stream()
                .filter(s -> s.getProductId().equals(p1.getId())).findFirst().orElseThrow();
        assertEquals(57, s1.getSuggestedOrderQuantity()); // 60 - 3

        // 3. Generate consolidated draft POs for p1, p2 (same supplier A) and p3 (supplier B)
        List<ShipmentDTO> pos = reorderingService.generateConsolidatedDraftPos(GenerateDraftPosRequest.builder()
                .productIds(List.of(p1.getId(), p2.getId(), p3.getId()))
                .notes("Weekly auto-replenishment")
                .build());

        assertEquals(2, pos.size());
        ShipmentDTO poA = pos.stream().filter(po -> po.getSupplierId().equals(supA.getId())).findFirst().orElseThrow();
        ShipmentDTO poB = pos.stream().filter(po -> po.getSupplierId().equals(supB.getId())).findFirst().orElseThrow();
        assertEquals(2, poA.getItems().size());
        assertEquals(1, poB.getItems().size());
        assertEquals(98, poB.getItems().get(0).getOrderedQuantity()); // 100 - 2
    }
}
