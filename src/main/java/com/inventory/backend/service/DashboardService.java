package com.inventory.backend.service;

import com.inventory.backend.dto.DashboardStatsDTO;
import com.inventory.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final WarehouseRepository warehouseRepository;
    private final StorageLocationRepository storageLocationRepository;
    private final UserRepository userRepository;
    private final ShipmentRepository shipmentRepository;
    private final StockService stockService;
    private final ProductService productService;

    public DashboardStatsDTO getDashboardStats() {
        long totalProducts = productRepository.count();
        long totalCategories = categoryRepository.count();
        long totalSuppliers = supplierRepository.count();
        long totalWarehouses = warehouseRepository.count();
        long totalLocations = storageLocationRepository.count();
        long totalUsers = userRepository.count();
        long lowStockCount = productRepository.countLowStockProducts();
        long pendingShipments = shipmentRepository.countPendingShipments();

        return DashboardStatsDTO.builder()
                .totalProducts(totalProducts)
                .totalCategories(totalCategories)
                .totalSuppliers(totalSuppliers)
                .totalWarehouses(totalWarehouses)
                .totalLocations(totalLocations)
                .totalUsers(totalUsers)
                .lowStockCount(lowStockCount)
                .pendingShipmentsCount(pendingShipments)
                .lowStockProducts(productService.getLowStockProducts())
                .recentTransactions(stockService.getRecentTransactions(8))
                .build();
    }
}
