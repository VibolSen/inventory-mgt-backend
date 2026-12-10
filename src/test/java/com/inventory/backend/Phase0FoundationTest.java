package com.inventory.backend;

import com.inventory.backend.dto.*;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.model.*;
import com.inventory.backend.model.enums.*;
import com.inventory.backend.repository.*;
import com.inventory.backend.service.ShipmentService;
import com.inventory.backend.service.StockService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase0FoundationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private StockService stockService;

    @Autowired
    private ShipmentService shipmentService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    @DisplayName("Task 0.1: JWT Login, BCrypt hashing, /api/auth/me, and RBAC enforcement")
    void testJwtAuthAndRbac() throws Exception {
        // Seeded admin password should be BCrypt-hashed
        User admin = userRepository.findByUsername("admin").orElseThrow();
        assertTrue(passwordEncoder.matches("admin123", admin.getPassword()));
        assertNotEquals("admin123", admin.getPassword());

        // 1. Unauthenticated request to protected endpoint returns 401
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized());

        // 2. Login as warehouse1 -> get access token
        MvcResult warehouseLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"warehouse1\",\"password\":\"warehouse123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.role").value("WAREHOUSE_STAFF"))
                .andReturn();

        String warehouseBody = warehouseLogin.getResponse().getContentAsString();
        String warehouseToken = extractJsonString(warehouseBody, "accessToken");

        // 3. Warehouse staff can GET /api/products and /api/auth/me
        mockMvc.perform(get("/api/products")
                        .header("Authorization", "Bearer " + warehouseToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + warehouseToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("warehouse1"));

        // 4. Warehouse staff CANNOT create/modify products or access /api/users (403 Forbidden)
        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + warehouseToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"TEST-403\",\"name\":\"Blocked\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + warehouseToken))
                .andExpect(status().isForbidden());

        // 5. Admin login succeeds and can access /api/users
        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String adminToken = extractJsonString(adminLogin.getResponse().getContentAsString(), "accessToken");
        String adminRefresh = extractJsonString(adminLogin.getResponse().getContentAsString(), "refreshToken");

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // 6. Refresh token returns a fresh access token
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + adminRefresh + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    @Test
    @DisplayName("Task 0.2: Stock adjustment governance, approval threshold, and anti-self-approval")
    void testStockAdjustmentGovernance() {
        User admin = userRepository.findByUsername("admin").orElseThrow();
        User warehouse = userRepository.findByUsername("warehouse1").orElseThrow();

        Category cat = categoryRepository.save(Category.builder().name("Gov Cat " + System.nanoTime()).build());
        Product expensiveProduct = productRepository.save(Product.builder()
                .sku("GOV-" + System.nanoTime())
                .name("High Value Scanner")
                .unitPrice(BigDecimal.valueOf(250.00))
                .costPrice(BigDecimal.valueOf(100.00))
                .stockQuantity(20)
                .minStockLevel(5)
                .category(cat)
                .status(ProductStatus.ACTIVE)
                .build());

        // 1. Small adjustment ($200 <= $500 threshold) applies immediately
        StockTransactionDTO smallAdj = stockService.adjustStock(StockAdjustmentRequest.builder()
                .productId(expensiveProduct.getId())
                .quantityChange(-2)
                .reasonCode(AdjustmentReasonCode.DAMAGE)
                .userId(warehouse.getId())
                .deviceId("HANDHELD-01")
                .notes("2 damaged on shelf")
                .build());

        assertEquals(ApprovalStatus.APPROVED, smallAdj.getApprovalStatus());
        assertEquals(20, smallAdj.getBeforeBalance());
        assertEquals(18, smallAdj.getBalanceAfter());
        assertEquals(AdjustmentReasonCode.DAMAGE, smallAdj.getReasonCode());
        assertEquals("HANDHELD-01", smallAdj.getDeviceId());
        assertEquals(0, BigDecimal.valueOf(200.00).compareTo(smallAdj.getFinancialImpact()));
        assertEquals(18, productRepository.findById(expensiveProduct.getId()).orElseThrow().getStockQuantity());

        // 2. High-value adjustment ($1000 > $500 threshold) queues as PENDING_APPROVAL without changing stock
        StockTransactionDTO highValueAdj = stockService.adjustStock(StockAdjustmentRequest.builder()
                .productId(expensiveProduct.getId())
                .quantityChange(-10)
                .reasonCode(AdjustmentReasonCode.THEFT)
                .userId(warehouse.getId())
                .deviceId("HANDHELD-01")
                .notes("Shrinkage investigation")
                .build());

        assertEquals(ApprovalStatus.PENDING_APPROVAL, highValueAdj.getApprovalStatus());
        assertEquals(18, productRepository.findById(expensiveProduct.getId()).orElseThrow().getStockQuantity());
        assertTrue(stockService.getPendingAdjustments().stream().anyMatch(t -> t.getId().equals(highValueAdj.getId())));

        // 3. Self-approval must be rejected
        assertThrows(InvalidOperationException.class, () ->
                stockService.approveAdjustment(highValueAdj.getId(),
                        AdjustmentApprovalRequest.builder().approverUserId(warehouse.getId()).notes("Self").build()));

        // 4. Supervisor (admin) approval applies the stock change
        StockTransactionDTO approved = stockService.approveAdjustment(highValueAdj.getId(),
                AdjustmentApprovalRequest.builder().approverUserId(admin.getId()).notes("Verified CCTV").build());

        assertEquals(ApprovalStatus.APPROVED, approved.getApprovalStatus());
        assertEquals(8, approved.getBalanceAfter());
        assertEquals(admin.getId(), approved.getApprovedByUserId());
        assertEquals(8, productRepository.findById(expensiveProduct.getId()).orElseThrow().getStockQuantity());
    }

    @Test
    @DisplayName("Task 0.3: Cumulative partial shipment receiving, back-order balance, and receipt history")
    void testCumulativePartialShipmentReceiving() {
        Category cat = categoryRepository.save(Category.builder().name("Partial Cat " + System.nanoTime()).build());
        Supplier supplier = supplierRepository.save(Supplier.builder()
                .name("Split Vendor " + System.nanoTime())
                .contactPerson("Sok")
                .build());
        Product prod = productRepository.save(Product.builder()
                .sku("PARTIAL-" + System.nanoTime())
                .name("Bulk Coffee")
                .unitPrice(BigDecimal.valueOf(20.00))
                .costPrice(BigDecimal.valueOf(10.00))
                .stockQuantity(10)
                .minStockLevel(5)
                .category(cat)
                .supplier(supplier)
                .status(ProductStatus.ACTIVE)
                .build());

        // Order 50 units
        ShipmentDTO created = shipmentService.createShipment(ShipmentCreateRequest.builder()
                .supplierId(supplier.getId())
                .expectedDate(LocalDate.now().plusDays(2))
                .items(List.of(ShipmentItemRequest.builder()
                        .productId(prod.getId())
                        .orderedQuantity(50)
                        .unitCost(BigDecimal.valueOf(10.00))
                        .build()))
                .build());

        Long itemId = created.getItems().get(0).getId();
        assertEquals(50, created.getTotalRemainingQuantity());

        // Delivery 1: Receive 20 units
        ShipmentDTO afterFirst = shipmentService.checkInDelivery(created.getId(), ShipmentCheckInRequest.builder()
                .notes("Truck 1 of 2")
                .items(List.of(ShipmentCheckInItemRequest.builder()
                        .itemId(itemId)
                        .receivedQuantity(20)
                        .damagedQuantity(0)
                        .build()))
                .build());

        assertEquals(ShipmentStatus.PARTIALLY_RECEIVED, afterFirst.getStatus());
        assertEquals(20, afterFirst.getTotalReceivedQuantity());
        assertEquals(30, afterFirst.getTotalRemainingQuantity());
        assertEquals(30, productRepository.findById(prod.getId()).orElseThrow().getStockQuantity());
        assertEquals(1, afterFirst.getReceipts().size());

        // Delivery 2: Receive remaining 30 units (must accumulate to 50, NOT overwrite to 30)
        ShipmentDTO afterSecond = shipmentService.checkInDelivery(created.getId(), ShipmentCheckInRequest.builder()
                .notes("Truck 2 of 2")
                .items(List.of(ShipmentCheckInItemRequest.builder()
                        .itemId(itemId)
                        .receivedQuantity(30)
                        .damagedQuantity(0)
                        .build()))
                .build());

        assertEquals(ShipmentStatus.FULLY_RECEIVED, afterSecond.getStatus());
        assertEquals(50, afterSecond.getTotalReceivedQuantity());
        assertEquals(0, afterSecond.getTotalRemainingQuantity());
        assertEquals(60, productRepository.findById(prod.getId()).orElseThrow().getStockQuantity());
        assertEquals(2, afterSecond.getReceipts().size());
    }

    private String extractJsonString(String json, String field) {
        String key = "\"" + field + "\":\"";
        int start = json.indexOf(key);
        assertTrue(start >= 0, "Field " + field + " not found in JSON: " + json);
        start += key.length();
        int end = json.indexOf("\"", start);
        return json.substring(start, end);
    }
}
