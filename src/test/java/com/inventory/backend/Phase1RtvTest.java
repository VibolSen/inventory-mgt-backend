package com.inventory.backend;

import com.inventory.backend.dto.*;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.Supplier;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.model.enums.RtvStatus;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.SupplierRepository;
import com.inventory.backend.service.RtvService;
import com.inventory.backend.service.ShipmentService;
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
class Phase1RtvTest {

    @Autowired
    private ShipmentService shipmentService;

    @Autowired
    private RtvService rtvService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    @DisplayName("Task 1.4: Inbound damaged goods auto-quarantine, RTV authorize/ship/credit & write-off")
    void testAutoQuarantineRtvLifecycleAndWriteOff() {
        Category cat = categoryRepository.save(Category.builder().name("RTV Cat " + System.nanoTime()).build());
        Supplier sup = supplierRepository.save(Supplier.builder().name("RTV Vendor " + System.nanoTime()).build());
        Product prod = productRepository.save(Product.builder()
                .sku("RTV-SKU-" + System.nanoTime())
                .name("Glass Syrup Bottle")
                .unitPrice(BigDecimal.valueOf(12.00))
                .costPrice(BigDecimal.valueOf(6.00))
                .stockQuantity(10)
                .minStockLevel(3)
                .category(cat)
                .supplier(sup)
                .status(ProductStatus.ACTIVE)
                .build());

        // 1. Check in shipment with 3 damaged units -> must auto-create QUARANTINED RTV
        ShipmentDTO ship = shipmentService.createShipment(ShipmentCreateRequest.builder()
                .supplierId(sup.getId())
                .expectedDate(LocalDate.now())
                .items(List.of(ShipmentItemRequest.builder()
                        .productId(prod.getId())
                        .orderedQuantity(20)
                        .unitCost(BigDecimal.valueOf(6.00))
                        .build()))
                .build());

        shipmentService.checkInDelivery(ship.getId(), ShipmentCheckInRequest.builder()
                .items(List.of(ShipmentCheckInItemRequest.builder()
                        .itemId(ship.getItems().get(0).getId())
                        .receivedQuantity(17)
                        .damagedQuantity(3)
                        .notes("3 cracked bottles")
                        .build()))
                .build());

        List<ReturnToVendorDTO> rtvs = rtvService.filterRtvs(RtvStatus.QUARANTINED, sup.getId(), prod.getId(), null);
        assertEquals(1, rtvs.size());
        ReturnToVendorDTO autoRtv = rtvs.get(0);
        assertEquals(3, autoRtv.getQuantity());
        assertEquals(0, BigDecimal.valueOf(18.00).compareTo(autoRtv.getTotalValue()));

        // 2. Authorize -> Ship -> Credit lifecycle
        ReturnToVendorDTO authorized = rtvService.authorizeRtv(autoRtv.getId(),
                RtvActionRequest.builder().vendorRmaNumber("RMA-9988").build());
        assertEquals(RtvStatus.RTV_AUTHORIZED, authorized.getStatus());
        assertEquals("RMA-9988", authorized.getVendorRmaNumber());

        ReturnToVendorDTO shipped = rtvService.shipToVendor(autoRtv.getId(),
                RtvActionRequest.builder().notes("Picked up by courier").build());
        assertEquals(RtvStatus.SHIPPED_TO_VENDOR, shipped.getStatus());

        ReturnToVendorDTO credited = rtvService.recordCredit(autoRtv.getId(),
                RtvActionRequest.builder().creditAmount(BigDecimal.valueOf(18.00)).build());
        assertEquals(RtvStatus.CREDITED, credited.getStatus());
        assertNotNull(credited.getResolvedAt());

        // 3. Direct Quarantine -> Write-off workflow
        ReturnToVendorDTO manualQuarantine = rtvService.createRtv(ReturnToVendorRequest.builder()
                .supplierId(sup.getId())
                .productId(prod.getId())
                .quantity(2)
                .reason("Broken in aisle")
                .build());
        ReturnToVendorDTO writtenOff = rtvService.writeOff(manualQuarantine.getId(),
                RtvActionRequest.builder().notes("Disposed per SOP").build());
        assertEquals(RtvStatus.WRITTEN_OFF, writtenOff.getStatus());
        assertNotNull(writtenOff.getResolvedAt());
    }
}
