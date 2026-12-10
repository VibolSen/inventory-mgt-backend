package com.inventory.backend;

import com.inventory.backend.dto.*;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.InventoryLot;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.enums.LotStatus;
import com.inventory.backend.model.enums.PickListStatus;
import com.inventory.backend.model.enums.PickStrategy;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.InventoryLotRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.service.FulfillmentService;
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
class Phase2FulfillmentTest {

    @Autowired
    private FulfillmentService fulfillmentService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private InventoryLotRepository lotRepository;

    @Test
    void fefoPickPackVerifyAndShipLifecycle() {
        Category cat = categoryRepository.save(Category.builder()
                .name("Fulfillment Cat")
                .description("Test")
                .build());

        Product product = productRepository.save(Product.builder()
                .sku("FUL-SKU-01")
                .name("Cold Brew Concentrate")
                .barcode("885000123456")
                .unitPrice(new BigDecimal("18.00"))
                .costPrice(new BigDecimal("9.00"))
                .stockQuantity(30)
                .minStockLevel(5)
                .category(cat)
                .build());

        // Later-expiring lot
        lotRepository.save(InventoryLot.builder()
                .lotNumber("LOT-LATER")
                .product(product)
                .quantity(20)
                .expiryDate(LocalDate.now().plusDays(90))
                .status(LotStatus.ACTIVE)
                .build());

        // Earlier-expiring lot (FEFO must pick this one first!)
        InventoryLot earlierLot = lotRepository.save(InventoryLot.builder()
                .lotNumber("LOT-EARLIER")
                .product(product)
                .quantity(10)
                .expiryDate(LocalDate.now().plusDays(15))
                .status(LotStatus.EXPIRING_SOON)
                .build());

        // 1. Create WAVE pick list with FEFO policy
        PickListDTO pl = fulfillmentService.createPickList(PickListCreateRequest.builder()
                .strategy(PickStrategy.WAVE)
                .routingPolicy("FEFO")
                .orderReferences("SO-5001, SO-5002")
                .items(List.of(PickListCreateRequest.PickLineRequest.builder()
                        .productId(product.getId())
                        .requestedQuantity(6)
                        .build()))
                .build());

        assertEquals(PickListStatus.OPEN, pl.getStatus());
        assertEquals("LOT-EARLIER", pl.getItems().get(0).getLotNumber());

        Long itemId = pl.getItems().get(0).getId();

        // 2. Confirm pick
        PickListDTO picked = fulfillmentService.confirmPicks(pl.getId(), PickConfirmRequest.builder()
                .items(List.of(PickConfirmRequest.PickedItemEntry.builder()
                        .itemId(itemId)
                        .pickedQuantity(6)
                        .build()))
                .build());
        assertEquals(PickListStatus.PICKED, picked.getStatus());

        // 3. Barcode pack verification
        PickListDTO packed = fulfillmentService.verifyPackScan(pl.getId(), PackVerifyRequest.builder()
                .barcodeOrSku("885000123456")
                .build());
        assertEquals(PickListStatus.PACKED, packed.getStatus());
        assertTrue(packed.getItems().get(0).isPackedVerified());

        // 4. Ship pick list -> deducts product stock (30->24) and lot stock (10->4)
        PickListDTO shipped = fulfillmentService.shipPickList(pl.getId(), ShipPickListRequest.builder()
                .carrierName("DHL Express")
                .trackingNumber("DHL-998877")
                .shippingLabelRef("LBL-5001.pdf")
                .build());

        assertEquals(PickListStatus.SHIPPED, shipped.getStatus());
        assertEquals("DHL Express", shipped.getCarrierName());
        assertEquals(24, productRepository.findById(product.getId()).orElseThrow().getStockQuantity());
        assertEquals(4, lotRepository.findById(earlierLot.getId()).orElseThrow().getQuantity());
    }
}
