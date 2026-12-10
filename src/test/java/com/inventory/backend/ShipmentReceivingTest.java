package com.inventory.backend;

import com.inventory.backend.dto.*;
import com.inventory.backend.model.*;
import com.inventory.backend.model.StockTransaction;
import com.inventory.backend.model.enums.*;
import com.inventory.backend.repository.*;
import com.inventory.backend.service.ShipmentService;
import org.junit.jupiter.api.BeforeEach;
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
class ShipmentReceivingTest {

    @Autowired
    private ShipmentService shipmentService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private StockTransactionRepository stockTransactionRepository;

    private Supplier testSupplier;
    private Product testProductA;
    private Product testProductB;

    @BeforeEach
    void setUp() {
        Category category = categoryRepository.save(Category.builder()
                .name("Shipment Cat " + System.currentTimeMillis())
                .build());

        testSupplier = supplierRepository.save(Supplier.builder()
                .name("Prime Vendor " + System.currentTimeMillis())
                .contactPerson("Dara")
                .email("dara@vendor.com")
                .phone("+855 12 888 777")
                .paymentTerms("Net 30")
                .build());

        testProductA = productRepository.save(Product.builder()
                .sku("REC-001-" + System.currentTimeMillis())
                .name("Stock Item A")
                .unitPrice(BigDecimal.valueOf(15.00))
                .costPrice(BigDecimal.valueOf(8.00))
                .stockQuantity(10)
                .minStockLevel(5)
                .category(category)
                .supplier(testSupplier)
                .status(ProductStatus.ACTIVE)
                .build());

        testProductB = productRepository.save(Product.builder()
                .sku("REC-002-" + System.currentTimeMillis())
                .name("Stock Item B")
                .unitPrice(BigDecimal.valueOf(25.00))
                .costPrice(BigDecimal.valueOf(14.00))
                .stockQuantity(5)
                .minStockLevel(2)
                .category(category)
                .supplier(testSupplier)
                .status(ProductStatus.ACTIVE)
                .build());
    }

    @Test
    @DisplayName("Requirements 4 & 5: Receiving Workflows - Inbound shipment check-in, damaged status, and real-time stock increments")
    void testShipmentCheckInWithDamagesAndStockIncrement() {
        // 1. Create Inbound Shipment / PO (Order: 50x Item A, 30x Item B)
        ShipmentCreateRequest createReq = ShipmentCreateRequest.builder()
                .supplierId(testSupplier.getId())
                .trackingNumber("TRACK-998811")
                .expectedDate(LocalDate.now().plusDays(3))
                .notes("Monthly restocking")
                .items(List.of(
                        ShipmentItemRequest.builder()
                                .productId(testProductA.getId())
                                .orderedQuantity(50)
                                .unitCost(BigDecimal.valueOf(8.50)) // new cost
                                .build(),
                        ShipmentItemRequest.builder()
                                .productId(testProductB.getId())
                                .orderedQuantity(30)
                                .unitCost(BigDecimal.valueOf(14.50))
                                .build()
                ))
                .build();

        ShipmentDTO shipment = shipmentService.createShipment(createReq);
        assertEquals(ShipmentStatus.PENDING, shipment.getStatus());
        assertEquals(2, shipment.getItems().size());

        Long itemAId = shipment.getItems().get(0).getId();
        Long itemBId = shipment.getItems().get(1).getId();

        // 2. Perform Delivery Check-in:
        // Item A: 45 received in good condition, 5 damaged
        // Item B: 30 received in good condition, 0 damaged
        ShipmentCheckInRequest checkInReq = ShipmentCheckInRequest.builder()
                .notes("Delivery inspected at dock #2")
                .items(List.of(
                        ShipmentCheckInItemRequest.builder()
                                .itemId(itemAId)
                                .receivedQuantity(45)
                                .damagedQuantity(5)
                                .unitCost(BigDecimal.valueOf(8.50))
                                .notes("5 units damaged during transit")
                                .build(),
                        ShipmentCheckInItemRequest.builder()
                                .itemId(itemBId)
                                .receivedQuantity(30)
                                .damagedQuantity(0)
                                .unitCost(BigDecimal.valueOf(14.50))
                                .build()
                ))
                .build();

        ShipmentDTO checkedIn = shipmentService.checkInDelivery(shipment.getId(), checkInReq);

        // Status should reflect DAMAGED because 5 units were damaged
        assertEquals(ShipmentStatus.DAMAGED, checkedIn.getStatus());
        assertNotNull(checkedIn.getReceivedDate());

        // 3. Verify Real-Time Stock Increment:
        // Item A initial (10) + 45 received = 55 (damaged units are not added to usable inventory)
        // Item B initial (5) + 30 received = 35
        Product updatedA = productRepository.findById(testProductA.getId()).orElseThrow();
        Product updatedB = productRepository.findById(testProductB.getId()).orElseThrow();

        assertEquals(55, updatedA.getStockQuantity());
        assertEquals(BigDecimal.valueOf(8.50), updatedA.getCostPrice()); // Cost price updated
        assertEquals(35, updatedB.getStockQuantity());

        // 4. Verify Stock Transaction Audit Records
        List<StockTransaction> txA = stockTransactionRepository.findByProductIdOrderByCreatedAtDesc(testProductA.getId());
        assertTrue(txA.stream().anyMatch(t -> t.getType() == TransactionType.RECEIVING && t.getQuantityChanged() == 45));
        assertTrue(txA.stream().anyMatch(t -> t.getType() == TransactionType.DAMAGE));
    }
}
