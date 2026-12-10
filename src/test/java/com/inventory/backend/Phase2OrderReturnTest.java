package com.inventory.backend;

import com.inventory.backend.dto.OrderReturnCreateRequest;
import com.inventory.backend.dto.OrderReturnDTO;
import com.inventory.backend.dto.OrderReturnProcessRequest;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.enums.OrderReturnStatus;
import com.inventory.backend.model.enums.ReturnDisposition;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.service.OrderReturnService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase2OrderReturnTest {

    @Autowired
    private OrderReturnService orderReturnService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    void processesRestockQuarantineAndWriteOffDispositions() {
        Category cat = categoryRepository.save(Category.builder().name("Returns Cat").description("Test").build());
        Product pGood = productRepository.save(Product.builder()
                .sku("RET-GOOD").name("Sealed Mouse").unitPrice(new BigDecimal("30.00"))
                .costPrice(new BigDecimal("15.00")).stockQuantity(10).minStockLevel(2).category(cat).build());
        Product pDamaged = productRepository.save(Product.builder()
                .sku("RET-DMG").name("Cracked Screen").unitPrice(new BigDecimal("100.00"))
                .costPrice(new BigDecimal("60.00")).stockQuantity(5).minStockLevel(1).category(cat).build());

        OrderReturnDTO created = orderReturnService.createReturn(OrderReturnCreateRequest.builder()
                .orderReference("SO-8801")
                .reason("Customer returned 2 items")
                .items(List.of(
                        OrderReturnCreateRequest.ReturnLineRequest.builder()
                                .productId(pGood.getId()).quantity(3).build(),
                        OrderReturnCreateRequest.ReturnLineRequest.builder()
                                .productId(pDamaged.getId()).quantity(1).build()
                ))
                .build());

        assertEquals(OrderReturnStatus.RECEIVED, created.getStatus());

        OrderReturnDTO processed = orderReturnService.processReturn(created.getId(), OrderReturnProcessRequest.builder()
                .items(List.of(
                        OrderReturnProcessRequest.DispositionDecision.builder()
                                .itemId(created.getItems().get(0).getId())
                                .disposition(ReturnDisposition.RESTOCK)
                                .inspectionNotes("Factory sealed")
                                .build(),
                        OrderReturnProcessRequest.DispositionDecision.builder()
                                .itemId(created.getItems().get(1).getId())
                                .disposition(ReturnDisposition.WRITE_OFF)
                                .inspectionNotes("Unsalvageable")
                                .build()
                ))
                .build());

        assertEquals(OrderReturnStatus.PROCESSED, processed.getStatus());
        assertEquals(13, productRepository.findById(pGood.getId()).orElseThrow().getStockQuantity()); // 10 + 3
        assertEquals(5, productRepository.findById(pDamaged.getId()).orElseThrow().getStockQuantity()); // write-off does not restock
    }
}
