package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardStatsDTO {
    private long totalProducts;
    private long totalCategories;
    private long totalSuppliers;
    private long totalWarehouses;
    private long totalLocations;
    private long totalUsers;
    private long lowStockCount;
    private long pendingShipmentsCount;
    private List<ProductDTO> lowStockProducts;
    private List<StockTransactionDTO> recentTransactions;
}
