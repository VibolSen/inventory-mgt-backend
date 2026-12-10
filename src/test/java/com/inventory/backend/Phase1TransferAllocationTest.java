package com.inventory.backend;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InsufficientStockException;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.enums.AllocationStatus;
import com.inventory.backend.model.enums.LocationType;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.model.enums.TransferStatus;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.service.TransferAllocationService;
import com.inventory.backend.service.WarehouseService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase1TransferAllocationTest {

    @Autowired
    private WarehouseService warehouseService;

    @Autowired
    private TransferAllocationService transferAllocationService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    @DisplayName("Task 1.5: Inter-location transfer (DRAFT -> IN_TRANSIT -> RECEIVED) and Order Allocations")
    void testInterLocationTransferAndOrderAllocations() {
        WarehouseDTO whA = warehouseService.createWarehouse(WarehouseRequest.builder()
                .code("WHA-" + System.nanoTime() % 10000).name("Warehouse A").build());
        WarehouseDTO whB = warehouseService.createWarehouse(WarehouseRequest.builder()
                .code("WHB-" + System.nanoTime() % 10000).name("Warehouse B").build());

        StorageLocationDTO binA = warehouseService.createLocation(StorageLocationRequest.builder()
                .warehouseId(whA.getId()).zone("A").bin("B1").type(LocationType.STORAGE).build());
        StorageLocationDTO binB = warehouseService.createLocation(StorageLocationRequest.builder()
                .warehouseId(whB.getId()).zone("B").bin("B1").type(LocationType.STORAGE).build());

        Category cat = categoryRepository.save(Category.builder().name("Trf Cat " + System.nanoTime()).build());
        Product prod = productRepository.save(Product.builder()
                .sku("TRF-" + System.nanoTime())
                .name("Industrial Label Roll")
                .unitPrice(BigDecimal.valueOf(18.00))
                .costPrice(BigDecimal.valueOf(9.00))
                .stockQuantity(0)
                .minStockLevel(5)
                .category(cat)
                .status(ProductStatus.ACTIVE)
                .build());

        // Seed 50 units at binA
        warehouseService.upsertBalance(InventoryBalanceRequest.builder()
                .productId(prod.getId()).locationId(binA.getId()).onHandQty(50).reservedQty(0).inTransitQty(0).build());

        // 1. Reserve 15 units for Order SO-1001 -> ATP at binA drops to 35
        StockAllocationDTO alloc = transferAllocationService.createAllocation(StockAllocationRequest.builder()
                .orderReference("SO-1001")
                .productId(prod.getId())
                .locationId(binA.getId())
                .quantity(15)
                .build());
        assertEquals(AllocationStatus.RESERVED, alloc.getStatus());

        // Over-allocation (40 > 35 ATP) must fail
        assertThrows(InsufficientStockException.class, () ->
                transferAllocationService.createAllocation(StockAllocationRequest.builder()
                        .orderReference("SO-1002")
                        .productId(prod.getId())
                        .locationId(binA.getId())
                        .quantity(40)
                        .build()));

        // 2. Transfer 20 units from binA -> binB
        StockTransferDTO draft = transferAllocationService.createTransfer(StockTransferRequest.builder()
                .sourceLocationId(binA.getId())
                .destinationLocationId(binB.getId())
                .notes("Replenish Warehouse B")
                .items(List.of(StockTransferRequest.StockTransferItemRequest.builder()
                        .productId(prod.getId()).quantity(20).build()))
                .build());
        assertEquals(TransferStatus.DRAFT, draft.getStatus());

        StockTransferDTO inTransit = transferAllocationService.dispatchTransfer(draft.getId());
        assertEquals(TransferStatus.IN_TRANSIT, inTransit.getStatus());
        InventoryBalanceDTO binBAfterDispatch = warehouseService.getBalances(null, binB.getId(), prod.getId()).get(0);
        assertEquals(20, binBAfterDispatch.getInTransitQty());
        assertEquals(0, binBAfterDispatch.getOnHandQty());

        StockTransferDTO received = transferAllocationService.receiveTransfer(draft.getId());
        assertEquals(TransferStatus.RECEIVED, received.getStatus());
        InventoryBalanceDTO binBAfterReceive = warehouseService.getBalances(null, binB.getId(), prod.getId()).get(0);
        assertEquals(0, binBAfterReceive.getInTransitQty());
        assertEquals(20, binBAfterReceive.getOnHandQty());

        // 3. Fulfill allocation at binA (binA onHand was 30, reserved 15 -> becomes onHand 15, reserved 0)
        StockAllocationDTO fulfilled = transferAllocationService.fulfillAllocation(alloc.getId());
        assertEquals(AllocationStatus.FULFILLED, fulfilled.getStatus());
        InventoryBalanceDTO binAFinal = warehouseService.getBalances(null, binA.getId(), prod.getId()).get(0);
        assertEquals(15, binAFinal.getOnHandQty());
        assertEquals(0, binAFinal.getReservedQty());
    }
}
