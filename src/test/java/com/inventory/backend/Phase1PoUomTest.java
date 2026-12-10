package com.inventory.backend;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.Supplier;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.model.enums.ShipmentStatus;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.SupplierRepository;
import com.inventory.backend.service.ShipmentService;
import com.inventory.backend.service.UomConversionService;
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
class Phase1PoUomTest {

    @Autowired
    private UomConversionService uomConversionService;

    @Autowired
    private ShipmentService shipmentService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    @DisplayName("Task 1.2: Carton barcode PO scan matching, automatic UOM conversion, and over-receipt flagging")
    void testPoScanMatchUomConversionAndOverReceiptGuard() {
        Category cat = categoryRepository.save(Category.builder().name("UOM Cat " + System.nanoTime()).build());
        Supplier sup = supplierRepository.save(Supplier.builder().name("UOM Supplier " + System.nanoTime()).build());
        Product prod = productRepository.save(Product.builder()
                .sku("UOM-SKU-" + System.nanoTime())
                .name("Mineral Water 500ml")
                .barcode("BASE-" + System.nanoTime())
                .unitPrice(BigDecimal.valueOf(1.50))
                .costPrice(BigDecimal.valueOf(0.60))
                .stockQuantity(10)
                .minStockLevel(5)
                .unitOfMeasure("bottle")
                .category(cat)
                .supplier(sup)
                .status(ProductStatus.ACTIVE)
                .build());

        // 1. Define CASE = 12 bottles with carton barcode
        String cartonBarcode = "CTN-" + System.nanoTime();
        UomConversionDTO caseUom = uomConversionService.createConversion(UomConversionRequest.builder()
                .productId(prod.getId())
                .uomName("CASE")
                .barcode(cartonBarcode)
                .conversionFactor(12)
                .build());
        assertEquals(12, caseUom.getConversionFactor());

        // 2. Create Shipment ordering 24 bottles (2 cases)
        ShipmentDTO shipment = shipmentService.createShipment(ShipmentCreateRequest.builder()
                .supplierId(sup.getId())
                .expectedDate(LocalDate.now().plusDays(1))
                .items(List.of(ShipmentItemRequest.builder()
                        .productId(prod.getId())
                        .orderedQuantity(24)
                        .unitCost(BigDecimal.valueOf(0.60))
                        .build()))
                .build());
        Long itemId = shipment.getItems().get(0).getId();

        // 3. Scan 2 cases -> matches PO line, converts to 24 bottles, NO over-receipt
        PoScanMatchResponse matchOk = shipmentService.matchScannedBarcode(shipment.getId(),
                PoScanMatchRequest.builder().barcode(cartonBarcode).quantity(2).build());
        assertTrue(matchOk.isMatched());
        assertEquals("CASE", matchOk.getScannedUom());
        assertEquals(24, matchOk.getConvertedBaseQuantity());
        assertFalse(matchOk.isOverReceiptWarning());

        // 4. Scan 3 cases (36 bottles > 24 ordered) -> flags over-receipt warning (+12)
        PoScanMatchResponse matchOver = shipmentService.matchScannedBarcode(shipment.getId(),
                PoScanMatchRequest.builder().barcode(cartonBarcode).quantity(3).build());
        assertTrue(matchOver.isMatched());
        assertTrue(matchOver.isOverReceiptWarning());
        assertEquals(12, matchOver.getOverReceiptQuantity());

        // 5. Over-receipt check-in is BLOCKED when allowOverReceipt is false
        assertThrows(InvalidOperationException.class, () ->
                shipmentService.checkInDelivery(shipment.getId(), ShipmentCheckInRequest.builder()
                        .items(List.of(ShipmentCheckInItemRequest.builder()
                                .itemId(itemId)
                                .receivedQuantity(3)
                                .receivedUom("CASE")
                                .allowOverReceipt(false)
                                .build()))
                        .build()));

        // Stock must remain untouched (10) after blocked over-receipt
        assertEquals(10, productRepository.findById(prod.getId()).orElseThrow().getStockQuantity());

        // 6. Valid check-in of 2 CASE -> automatically converts to 24 bottles and completes shipment
        ShipmentDTO checkedIn = shipmentService.checkInDelivery(shipment.getId(), ShipmentCheckInRequest.builder()
                .notes("Received 2 master cases")
                .items(List.of(ShipmentCheckInItemRequest.builder()
                        .itemId(itemId)
                        .receivedQuantity(2)
                        .receivedUom("CASE")
                        .build()))
                .build());

        assertEquals(ShipmentStatus.FULLY_RECEIVED, checkedIn.getStatus());
        assertEquals(24, checkedIn.getTotalReceivedQuantity());
        assertEquals(34, productRepository.findById(prod.getId()).orElseThrow().getStockQuantity());
    }
}
