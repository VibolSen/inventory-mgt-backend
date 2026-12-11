package com.inventory.backend.service;

import com.inventory.backend.dto.PagedResponse;
import com.inventory.backend.dto.ProductDTO;
import com.inventory.backend.dto.ProductRequest;
import com.inventory.backend.exception.InvalidOperationException;
import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.Supplier;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.model.enums.TransactionType;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.StockTransactionRepository;
import com.inventory.backend.security.CurrentUserService;
import com.inventory.backend.model.StockTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryService categoryService;
    private final SupplierService supplierService;
    private final StockTransactionRepository stockTransactionRepository;
    private final CurrentUserService currentUserService;

    /**
     * Unified query across categories, status, and search terms
     */
    public List<ProductDTO> searchProducts(Long categoryId, ProductStatus status, String query) {
        String cleanQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        return productRepository.searchProducts(categoryId, status, cleanQuery).stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public PagedResponse<ProductDTO> getProductsPaged(int page, int size, String sortBy, String dir) {
        int safeSize = Math.max(1, Math.min(size, 200));
        Sort sort = "desc".equalsIgnoreCase(dir) ? Sort.by(sortBy).descending() : Sort.by(sortBy).ascending();
        return PagedResponse.from(
                productRepository.findAll(PageRequest.of(Math.max(0, page), safeSize, sort)),
                this::toDTO
        );
    }

    /**
     * Efficient single-table querying by category ID
     */
    public List<ProductDTO> getProductsByCategoryId(Long categoryId) {
        return productRepository.findByCategoryId(categoryId).stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public List<ProductDTO> getProductsBySupplierId(Long supplierId) {
        return productRepository.findBySupplierId(supplierId).stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public List<ProductDTO> getLowStockProducts() {
        return productRepository.findLowStockProducts().stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public ProductDTO getProductById(Long id) {
        Product product = findEntityById(id);
        return toDTO(product);
    }

    public ProductDTO getProductByBarcode(String barcode) {
        Product product = productRepository.findByBarcode(barcode)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with barcode: " + barcode));
        return toDTO(product);
    }

    public Product findEntityById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + id));
    }

    @Transactional
    public ProductDTO createProduct(ProductRequest request) {
        if (productRepository.existsBySkuIgnoreCase(request.getSku())) {
            throw new InvalidOperationException("Product with SKU '" + request.getSku() + "' already exists.");
        }
        if (request.getBarcode() != null && !request.getBarcode().trim().isEmpty()) {
            if (productRepository.existsByBarcode(request.getBarcode().trim())) {
                throw new InvalidOperationException("Product with barcode '" + request.getBarcode() + "' already exists.");
            }
        }

        Category category = categoryService.findEntityById(request.getCategoryId());
        Supplier supplier = null;
        if (request.getSupplierId() != null) {
            supplier = supplierService.findEntityById(request.getSupplierId());
        }

        Product product = Product.builder()
                .sku(request.getSku().toUpperCase().trim())
                .name(request.getName().trim())
                .nameKm(request.getNameKm() != null && !request.getNameKm().trim().isEmpty() ? request.getNameKm().trim() : null)
                .description(request.getDescription())
                .descriptionKm(request.getDescriptionKm())
                .barcode(request.getBarcode() != null && !request.getBarcode().trim().isEmpty() ? request.getBarcode().trim() : null)
                .unitPrice(request.getUnitPrice() != null ? request.getUnitPrice() : BigDecimal.ZERO)
                .costPrice(request.getCostPrice() != null ? request.getCostPrice() : BigDecimal.ZERO)
                .stockQuantity(request.getStockQuantity() != null ? request.getStockQuantity() : 0)
                .minStockLevel(request.getMinStockLevel() != null ? request.getMinStockLevel() : 5)
                .reorderPoint(request.getReorderPoint())
                .maxStockLevel(request.getMaxStockLevel())
                .leadTimeDays(request.getLeadTimeDays() != null ? request.getLeadTimeDays() : 7)
                .unitOfMeasure(request.getUnitOfMeasure() != null ? request.getUnitOfMeasure() : "pcs")
                .category(category)
                .supplier(supplier)
                .status(request.getStatus() != null ? request.getStatus() : ProductStatus.ACTIVE)
                .bundle(Boolean.TRUE.equals(request.getBundle()))
                .build();

        Product saved = productRepository.save(product);

        // Record initial stock movement if initial stock > 0
        if (saved.getStockQuantity() > 0) {
            StockTransaction initialTx = StockTransaction.builder()
                    .product(saved)
                    .user(currentUserService.getCurrentUser())
                    .type(TransactionType.ADJUSTMENT)
                    .quantityChanged(saved.getStockQuantity())
                    .balanceAfter(saved.getStockQuantity())
                    .referenceType("INITIAL_INVENTORY")
                    .referenceId("INIT-" + saved.getId())
                    .notes("Initial stock entered on product creation")
                    .build();
            stockTransactionRepository.save(initialTx);
        }

        return toDTO(saved);
    }

    @Transactional
    public ProductDTO updateProduct(Long id, ProductRequest request) {
        Product product = findEntityById(id);

        if (!product.getSku().equalsIgnoreCase(request.getSku()) && productRepository.existsBySkuIgnoreCase(request.getSku())) {
            throw new InvalidOperationException("Product with SKU '" + request.getSku() + "' already exists.");
        }

        if (request.getBarcode() != null && !request.getBarcode().trim().isEmpty()) {
            if (!request.getBarcode().trim().equalsIgnoreCase(product.getBarcode()) && productRepository.existsByBarcode(request.getBarcode().trim())) {
                throw new InvalidOperationException("Product with barcode '" + request.getBarcode() + "' already exists.");
            }
        }

        Category category = categoryService.findEntityById(request.getCategoryId());
        Supplier supplier = null;
        if (request.getSupplierId() != null) {
            supplier = supplierService.findEntityById(request.getSupplierId());
        }

        product.setSku(request.getSku().toUpperCase().trim());
        product.setName(request.getName().trim());
        product.setNameKm(request.getNameKm() != null && !request.getNameKm().trim().isEmpty() ? request.getNameKm().trim() : null);
        product.setDescription(request.getDescription());
        product.setDescriptionKm(request.getDescriptionKm());
        product.setBarcode(request.getBarcode() != null && !request.getBarcode().trim().isEmpty() ? request.getBarcode().trim() : null);
        product.setUnitPrice(request.getUnitPrice() != null ? request.getUnitPrice() : product.getUnitPrice());
        product.setCostPrice(request.getCostPrice() != null ? request.getCostPrice() : product.getCostPrice());
        product.setMinStockLevel(request.getMinStockLevel() != null ? request.getMinStockLevel() : product.getMinStockLevel());
        if (request.getReorderPoint() != null) {
            product.setReorderPoint(request.getReorderPoint());
        }
        if (request.getMaxStockLevel() != null) {
            product.setMaxStockLevel(request.getMaxStockLevel());
        }
        if (request.getLeadTimeDays() != null) {
            product.setLeadTimeDays(request.getLeadTimeDays());
        }
        product.setUnitOfMeasure(request.getUnitOfMeasure() != null ? request.getUnitOfMeasure() : product.getUnitOfMeasure());
        product.setCategory(category);
        product.setSupplier(supplier);
        if (request.getStatus() != null) {
            product.setStatus(request.getStatus());
        }
        if (request.getBundle() != null) {
            product.setBundle(request.getBundle());
        }

        return toDTO(productRepository.save(product));
    }

    @Transactional
    public void deleteProduct(Long id) {
        Product product = findEntityById(id);
        // Soft delete / discontinue if transaction history exists, or delete
        product.setStatus(ProductStatus.DISCONTINUED);
        productRepository.save(product);
    }

    public ProductDTO toDTO(Product p) {
        return ProductDTO.builder()
                .id(p.getId())
                .sku(p.getSku())
                .name(p.getName())
                .nameKm(p.getNameKm())
                .description(p.getDescription())
                .descriptionKm(p.getDescriptionKm())
                .barcode(p.getBarcode())
                .unitPrice(p.getUnitPrice())
                .costPrice(p.getCostPrice())
                .stockQuantity(p.getStockQuantity())
                .minStockLevel(p.getMinStockLevel())
                .reorderPoint(p.getReorderPoint())
                .maxStockLevel(p.getMaxStockLevel())
                .leadTimeDays(p.getLeadTimeDays())
                .unitOfMeasure(p.getUnitOfMeasure())
                .categoryId(p.getCategory() != null ? p.getCategory().getId() : null)
                .categoryName(p.getCategory() != null ? p.getCategory().getName() : null)
                .supplierId(p.getSupplier() != null ? p.getSupplier().getId() : null)
                .supplierName(p.getSupplier() != null ? p.getSupplier().getName() : null)
                .status(p.getStatus())
                .bundle(Boolean.TRUE.equals(p.getBundle()))
                .lowStock(p.isLowStock())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }
}
