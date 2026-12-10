package com.inventory.backend;

import com.inventory.backend.dto.*;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.Shipment;
import com.inventory.backend.model.ShipmentItem;
import com.inventory.backend.model.Supplier;
import com.inventory.backend.model.enums.ShipmentStatus;
import com.inventory.backend.model.enums.ThreeWayMatchStatus;
import com.inventory.backend.repository.*;
import com.inventory.backend.service.SupplierPortalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase2SupplierPortalTest {

    @Autowired
    private SupplierPortalService portalService;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ShipmentRepository shipmentRepository;

    @Test
    void asnAndThreeWayInvoiceMatchingWorkflow() {
        Category cat = categoryRepository.save(Category.builder().name("Portal Cat").description("Test").build());
        Supplier supplier = supplierRepository.save(Supplier.builder().name("Global Supply Co").build());
        Product prod = productRepository.save(Product.builder()
                .sku("PORTAL-SKU").name("Industrial Sensor").unitPrice(new BigDecimal("50.00"))
                .costPrice(new BigDecimal("25.00")).stockQuantity(5).minStockLevel(2)
                .category(cat).supplier(supplier).build());

        Shipment po = Shipment.builder()
                .shipmentNumber("PO-PORTAL-01")
                .supplier(supplier)
                .status(ShipmentStatus.FULLY_RECEIVED)
                .totalCost(new BigDecimal("250.00"))
                .build();
        po.addItem(ShipmentItem.builder()
                .product(prod)
                .orderedQuantity(10)
                .receivedQuantity(10)
                .unitCost(new BigDecimal("25.00"))
                .itemStatus(ShipmentStatus.FULLY_RECEIVED)
                .build());
        po = shipmentRepository.save(po);

        // 1. Submit ASN -> updates tracking & ETA
        SupplierAsnDTO asn = portalService.submitAsn(SupplierAsnRequest.builder()
                .shipmentId(po.getId())
                .carrierName("Maersk Logistics")
                .trackingNumber("MSK-112233")
                .estimatedArrivalDate(LocalDate.now().plusDays(3))
                .shippedQuantity(10)
                .build());
        assertNotNull(asn.getAsnNumber());
        assertEquals("MSK-112233", shipmentRepository.findById(po.getId()).orElseThrow().getTrackingNumber());

        // 2. Submit mismatched quantity invoice -> QUANTITY_MISMATCH
        SupplierInvoiceDTO badInv = portalService.submitInvoice(SupplierInvoiceRequest.builder()
                .shipmentId(po.getId())
                .invoiceNumber("INV-BAD-01")
                .invoicedQuantity(12)
                .invoicedAmount(new BigDecimal("300.00"))
                .build());
        assertEquals(ThreeWayMatchStatus.QUANTITY_MISMATCH, badInv.getMatchStatus());

        // 3. Submit exact matching invoice -> MATCHED, then approve -> APPROVED
        SupplierInvoiceDTO goodInv = portalService.submitInvoice(SupplierInvoiceRequest.builder()
                .shipmentId(po.getId())
                .invoiceNumber("INV-OK-01")
                .invoicedQuantity(10)
                .invoicedAmount(new BigDecimal("250.00"))
                .build());
        assertEquals(ThreeWayMatchStatus.MATCHED, goodInv.getMatchStatus());

        SupplierInvoiceDTO approved = portalService.approveInvoice(goodInv.getId());
        assertEquals(ThreeWayMatchStatus.APPROVED, approved.getMatchStatus());
        assertNotNull(approved.getApprovedAt());
    }
}
