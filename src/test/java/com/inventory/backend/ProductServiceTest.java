package com.inventory.backend;

import com.inventory.backend.dto.ProductDTO;
import com.inventory.backend.dto.ProductRequest;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Supplier;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.SupplierRepository;
import com.inventory.backend.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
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
class ProductServiceTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    private Category testCategory;
    private Supplier testSupplier;

    @BeforeEach
    void setUp() {
        testCategory = categoryRepository.save(Category.builder()
                .name("Test Category " + System.currentTimeMillis())
                .description("Test Category Description")
                .build());

        testSupplier = supplierRepository.save(Supplier.builder()
                .name("Test Supplier " + System.currentTimeMillis())
                .contactPerson("Alice")
                .email("alice@test.com")
                .phone("+855 12 000 111")
                .build());
    }

    @Test
    @DisplayName("Requirement 1: Unified Product Catalog - Store and query by Category ID")
    void testUnifiedProductCatalogQueryByCategoryId() {
        ProductRequest req1 = ProductRequest.builder()
                .sku("TEST-SKU-001")
                .name("Product Alpha")
                .unitPrice(BigDecimal.valueOf(25.00))
                .costPrice(BigDecimal.valueOf(15.00))
                .stockQuantity(50)
                .minStockLevel(10)
                .categoryId(testCategory.getId())
                .supplierId(testSupplier.getId())
                .status(ProductStatus.ACTIVE)
                .build();

        ProductRequest req2 = ProductRequest.builder()
                .sku("TEST-SKU-002")
                .name("Product Beta")
                .unitPrice(BigDecimal.valueOf(50.00))
                .costPrice(BigDecimal.valueOf(30.00))
                .stockQuantity(3)
                .minStockLevel(5) // Low stock
                .categoryId(testCategory.getId())
                .supplierId(testSupplier.getId())
                .status(ProductStatus.ACTIVE)
                .build();

        productService.createProduct(req1);
        productService.createProduct(req2);

        // Query by category ID
        List<ProductDTO> productsByCategory = productService.getProductsByCategoryId(testCategory.getId());
        assertEquals(2, productsByCategory.size());

        // Test search
        List<ProductDTO> searchResults = productService.searchProducts(testCategory.getId(), ProductStatus.ACTIVE, "Alpha");
        assertEquals(1, searchResults.size());
        assertEquals("Product Alpha", searchResults.get(0).getName());

        // Test low stock detection
        List<ProductDTO> lowStock = productService.getLowStockProducts();
        assertTrue(lowStock.stream().anyMatch(p -> p.getSku().equals("TEST-SKU-002")));
    }
}
