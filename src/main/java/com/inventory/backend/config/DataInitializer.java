package com.inventory.backend.config;

import com.inventory.backend.model.*;
import com.inventory.backend.model.enums.*;
import com.inventory.backend.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final ShipmentRepository shipmentRepository;
    private final StockTransactionRepository stockTransactionRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final WarehouseRepository warehouseRepository;
    private final StorageLocationRepository storageLocationRepository;
    private final InventoryBalanceRepository inventoryBalanceRepository;
    private final ProductUomConversionRepository uomConversionRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final SerialAssetRepository serialAssetRepository;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(String... args) {
        // 0. Ensure users.role is VARCHAR(30) on MySQL (migrates legacy ENUM columns so new roles like SUPPLIER work)
        try {
            jdbcTemplate.execute("ALTER TABLE users MODIFY COLUMN role VARCHAR(30) NOT NULL");
        } catch (Exception ex) {
            log.debug("users.role column widen skipped: {}", ex.getMessage());
        }

        // Clean up any legacy POS-era CASHIER role rows (FK-safe) and idempotently ensure core role users exist
        try {
            int migrated = jdbcTemplate.update(
                    "UPDATE users SET role = 'WAREHOUSE_STAFF', status = 'INACTIVE' WHERE role = 'CASHIER'");
            if (migrated > 0) {
                log.info("Migrated {} legacy CASHIER user row(s) to INACTIVE WAREHOUSE_STAFF.", migrated);
            }
        } catch (Exception ex) {
            log.debug("Legacy role cleanup skipped: {}", ex.getMessage());
        }

        ensureUser("admin", "admin123", "System Administrator",
                "admin@inventory-mgt-backend.com", "+855 12 000 001", Role.ADMIN);
        ensureUser("manager1", "manager123", "Dara Sok (Inventory Manager)",
                "dara.manager@inventory-mgt-backend.com", "+855 12 000 002", Role.MANAGER);
        User warehouseUser = ensureUser("warehouse1", "warehouse123", "Vannak Chen (Dock Manager)",
                "vannak.warehouse@inventory-mgt-backend.com", "+855 12 000 003", Role.WAREHOUSE_STAFF);
        ensureUser("supplier1", "supplier123", "Michael Chang (Global Foods Vendor)",
                "vendor@globalfoods.com", "+855 12 345 678", Role.SUPPLIER);

        if (categoryRepository.count() > 0) {
            log.info("Database already seeded. Skipping initial catalog data load.");
            return;
        }

        log.info("Seeding initial inventory management sample data...");

        // 1. Seed Categories
        Category catBeverages = categoryRepository.save(Category.builder()
                .name("Beverages")
                .description("Coffee, teas, juices, soft drinks, and mineral water")
                .build());

        Category catGroceries = categoryRepository.save(Category.builder()
                .name("Groceries & Snacks")
                .description("Dry foods, packaged snacks, and grains")
                .build());

        Category catElectronics = categoryRepository.save(Category.builder()
                .name("Electronics & Gadgets")
                .description("Computer accessories, charging cables, and audio gear")
                .build());

        Category catBakery = categoryRepository.save(Category.builder()
                .name("Fresh Bakery")
                .description("Artisan bread, croissants, and pastries")
                .build());

        Category catOffice = categoryRepository.save(Category.builder()
                .name("Office Supplies")
                .description("Notebooks, pens, paper, and desk stationery")
                .build());

        // 2. Seed Suppliers
        Supplier supGlobal = supplierRepository.save(Supplier.builder()
                .name("Global Foods & Beverage Distribution")
                .contactPerson("Michael Chang")
                .email("mchang@globalfoods.com")
                .phone("+855 12 345 678")
                .address("Building 42, Russian Blvd, Phnom Penh")
                .paymentTerms("Net 30")
                .notes("Primary supplier for beverage and snack imports")
                .build());

        Supplier supTech = supplierRepository.save(Supplier.builder()
                .name("TechPrime Distribution Ltd")
                .contactPerson("Sarah Miller")
                .email("orders@techprime.io")
                .phone("+855 17 999 888")
                .address("Unit 108, St 271, Phnom Penh")
                .paymentTerms("Net 15")
                .notes("Certified distributor for consumer tech and accessories")
                .build());

        Supplier supBakery = supplierRepository.save(Supplier.builder()
                .name("Sunrise Bakery Supply Co.")
                .contactPerson("Jean-Luc Dupont")
                .email("contact@sunrisebakery.com")
                .phone("+855 92 111 222")
                .address("St 51, BKK1, Phnom Penh")
                .paymentTerms("Cash on Delivery")
                .notes("Daily fresh bakery deliveries")
                .build());

        Supplier supStationery = supplierRepository.save(Supplier.builder()
                .name("Apex Office & Stationery Inc.")
                .contactPerson("Dara Sok")
                .email("dara@apexoffice.com.kh")
                .phone("+855 88 555 4433")
                .address("Mao Tse Toung Blvd, Phnom Penh")
                .paymentTerms("Net 45")
                .notes("Wholesale office supplies")
                .build());

        // 3. Seed Unified Products
        Product p1 = createProduct("SKU-BEV-001", "Arabica Roast Coffee Beans 500g", "Premium dark roast organic coffee beans", "8851000101", 12.50, 7.20, 45, 10, "bag", catBeverages, supGlobal);
        Product p2 = createProduct("SKU-BEV-002", "Japanese Ceremonial Matcha 100g", "Stone ground grade-A green tea powder", "8851000102", 18.00, 10.50, 8, 10, "can", catBeverages, supGlobal);
        createProduct("SKU-BEV-003", "Sparkling Spring Water 500ml", "Naturally carbonated mineral water", "8851000103", 1.50, 0.65, 120, 24, "bottle", catBeverages, supGlobal);

        Product p4 = createProduct("SKU-GRO-001", "Organic Roasted Almonds 250g", "Lightly salted whole roasted almonds", "8851000201", 6.50, 3.80, 35, 10, "pack", catGroceries, supGlobal);
        createProduct("SKU-GRO-002", "Belgian Dark Chocolate 100g", "70% cocoa artisanal chocolate bar", "8851000202", 4.20, 2.10, 4, 8, "bar", catGroceries, supGlobal);

        Product p6 = createProduct("SKU-ELE-001", "USB-C Fast Charging Cable 2M", "Braided 100W PD nylon cable", "8851000301", 9.99, 4.00, 60, 15, "pcs", catElectronics, supTech);
        createProduct("SKU-ELE-002", "Wireless ANC Bluetooth Earbuds", "Active noise cancelling with 30h battery", "8851000302", 49.99, 26.00, 18, 5, "set", catElectronics, supTech);
        createProduct("SKU-ELE-003", "Ergonomic Optical Wireless Mouse", "Silent click 2.4GHz rechargeable mouse", "8851000303", 19.50, 9.50, 2, 5, "pcs", catElectronics, supTech);

        createProduct("SKU-BAK-001", "French Butter Croissant", "Freshly baked all-butter croissant", "8851000401", 2.20, 0.90, 30, 10, "pcs", catBakery, supBakery);
        createProduct("SKU-BAK-002", "Sourdough Bread Loaf 500g", "Naturally fermented crusty artisan loaf", "8851000402", 3.80, 1.60, 15, 5, "loaf", catBakery, supBakery);

        createProduct("SKU-OFF-001", "Hardcover Bullet Journal A5", "160gsm dotted paper premium journal", "8851000501", 14.00, 6.50, 25, 8, "pcs", catOffice, supStationery);
        createProduct("SKU-OFF-002", "Gel Roller Pens Set (10-pack)", "0.5mm smooth black ink pens", "8851000502", 7.50, 3.20, 40, 10, "box", catOffice, supStationery);

        // 4. Seed Sample Inbound Shipment for Receiving Workflow
        Shipment pendingShipment = Shipment.builder()
                .shipmentNumber("SHP-2026-001")
                .supplier(supGlobal)
                .user(warehouseUser)
                .trackingNumber("TRK-GLB-998822")
                .expectedDate(LocalDate.now().plusDays(2))
                .notes("Inbound stock replenishment for popular beverages and snacks")
                .status(ShipmentStatus.PENDING)
                .totalCost(BigDecimal.valueOf(450.00))
                .build();

        pendingShipment.addItem(ShipmentItem.builder()
                .product(p1).orderedQuantity(30).receivedQuantity(0).damagedQuantity(0)
                .unitCost(BigDecimal.valueOf(7.20)).itemStatus(ShipmentStatus.PENDING).build());
        pendingShipment.addItem(ShipmentItem.builder()
                .product(p2).orderedQuantity(20).receivedQuantity(0).damagedQuantity(0)
                .unitCost(BigDecimal.valueOf(10.50)).itemStatus(ShipmentStatus.PENDING).build());
        pendingShipment.addItem(ShipmentItem.builder()
                .product(p4).orderedQuantity(25).receivedQuantity(0).damagedQuantity(0)
                .unitCost(BigDecimal.valueOf(3.80)).itemStatus(ShipmentStatus.PENDING).build());
        shipmentRepository.save(pendingShipment);

        // 5. Seed Default Warehouses, Storage Locations & Multi-Location Balances
        Warehouse mainWh = warehouseRepository.save(Warehouse.builder()
                .code("WH-MAIN")
                .name("Phnom Penh Main Warehouse")
                .address("Russian Blvd, Phnom Penh")
                .phone("+855 12 800 100")
                .active(true)
                .build());

        Warehouse bkkStore = warehouseRepository.save(Warehouse.builder()
                .code("ST-BKK1")
                .name("BKK1 Distribution Center")
                .address("St 51, BKK1, Phnom Penh")
                .phone("+855 12 800 200")
                .active(true)
                .build());

        storageLocationRepository.save(StorageLocation.builder()
                .warehouse(mainWh).code("WH-MAIN-RCV-01").zone("RCV").aisle("01").shelf("S1").bin("B1")
                .type(LocationType.RECEIVING).maxCapacity(500).active(true).build());

        StorageLocation binA1 = storageLocationRepository.save(StorageLocation.builder()
                .warehouse(mainWh).code("WH-MAIN-A-01-S1-B1").zone("A").aisle("01").shelf("S1").bin("B1")
                .type(LocationType.STORAGE).maxCapacity(200).active(true).build());

        StorageLocation binB1 = storageLocationRepository.save(StorageLocation.builder()
                .warehouse(mainWh).code("WH-MAIN-B-01-S1-B1").zone("B").aisle("01").shelf("S1").bin("B1")
                .type(LocationType.STORAGE).maxCapacity(200).active(true).build());

        storageLocationRepository.save(StorageLocation.builder()
                .warehouse(mainWh).code("WH-MAIN-QRN-01").zone("QRN").aisle("01").shelf("S1").bin("B1")
                .type(LocationType.QUARANTINE).maxCapacity(100).active(true).build());

        StorageLocation retailFloor = storageLocationRepository.save(StorageLocation.builder()
                .warehouse(bkkStore).code("ST-BKK1-STR-01").zone("STR").aisle("01").shelf("S1").bin("B1")
                .type(LocationType.STORAGE).maxCapacity(150).active(true).build());

        inventoryBalanceRepository.save(InventoryBalance.builder()
                .product(p1).location(binA1).onHandQty(30).reservedQty(2).inTransitQty(10).build());
        inventoryBalanceRepository.save(InventoryBalance.builder()
                .product(p1).location(retailFloor).onHandQty(15).reservedQty(0).inTransitQty(0).build());
        inventoryBalanceRepository.save(InventoryBalance.builder()
                .product(p6).location(binB1).onHandQty(60).reservedQty(5).inTransitQty(0).build());

        // 6. Seed Sample Carton & Pallet UOM Conversions
        uomConversionRepository.save(ProductUomConversion.builder()
                .product(p1).uomName("CASE").barcode("CTN-BEV-001").conversionFactor(12).active(true).build());
        uomConversionRepository.save(ProductUomConversion.builder()
                .product(p1).uomName("PALLET").barcode("PLT-BEV-001").conversionFactor(120).active(true).build());
        uomConversionRepository.save(ProductUomConversion.builder()
                .product(p4).uomName("CASE").barcode("CTN-GRO-001").conversionFactor(24).active(true).build());

        // 7. Seed Sample Lots (FEFO / Expiry) & Serial Assets
        inventoryLotRepository.save(InventoryLot.builder()
                .lotNumber("LOT-BEV-2026-A")
                .batchCode("BCH-1001")
                .product(p1)
                .location(binA1)
                .quantity(30)
                .manufacturedDate(LocalDate.now().minusMonths(2))
                .expiryDate(LocalDate.now().plusMonths(6))
                .status(LotStatus.ACTIVE)
                .notes("Dark roast seasonal harvest")
                .build());

        inventoryLotRepository.save(InventoryLot.builder()
                .lotNumber("LOT-MTC-2026-EXP")
                .batchCode("BCH-1002")
                .product(p2)
                .location(binA1)
                .quantity(8)
                .manufacturedDate(LocalDate.now().minusMonths(11))
                .expiryDate(LocalDate.now().plusDays(12))
                .status(LotStatus.EXPIRING_SOON)
                .notes("Prioritize FEFO dispatch")
                .build());

        serialAssetRepository.save(SerialAsset.builder()
                .serialNumber("SN-ANC-2026-0001")
                .product(p6)
                .location(binB1)
                .status(SerialStatus.IN_STOCK)
                .warrantyStartDate(LocalDate.now().minusDays(15))
                .warrantyExpiryDate(LocalDate.now().plusYears(1))
                .lastInspectionDate(LocalDate.now().minusDays(15))
                .serviceHistory("[" + LocalDate.now().minusDays(15) + "] Dock QA passed")
                .notes("High-value serialized unit")
                .build());

        log.info("Sample inventory data seeding completed successfully!");
    }

    private Product createProduct(String sku, String name, String desc, String barcode,
                                  double price, double cost, int stock, int minStock,
                                  String uom, Category cat, Supplier sup) {
        Product p = Product.builder()
                .sku(sku)
                .name(name)
                .description(desc)
                .barcode(barcode)
                .unitPrice(BigDecimal.valueOf(price))
                .costPrice(BigDecimal.valueOf(cost))
                .stockQuantity(stock)
                .minStockLevel(minStock)
                .unitOfMeasure(uom)
                .category(cat)
                .supplier(sup)
                .status(ProductStatus.ACTIVE)
                .build();
        Product saved = productRepository.save(p);

        StockTransaction tx = StockTransaction.builder()
                .product(saved)
                .type(TransactionType.ADJUSTMENT)
                .beforeBalance(0)
                .quantityChanged(stock)
                .balanceAfter(stock)
                .reasonCode(AdjustmentReasonCode.INITIAL_LOAD)
                .approvalStatus(ApprovalStatus.APPROVED)
                .referenceType("INITIAL_INVENTORY")
                .referenceId("INIT-" + saved.getId())
                .notes("Initial catalog stock load")
                .build();
        stockTransactionRepository.save(tx);

        return saved;
    }

    private User ensureUser(String username, String rawPassword, String fullName,
                            String email, String phone, Role role) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            log.info("Seeding default {} user: {}", role, username);
            return userRepository.save(User.builder()
                    .username(username)
                    .password(passwordEncoder.encode(rawPassword))
                    .fullName(fullName)
                    .email(email)
                    .phone(phone)
                    .role(role)
                    .status(UserStatus.ACTIVE)
                    .build());
        });
    }
}
