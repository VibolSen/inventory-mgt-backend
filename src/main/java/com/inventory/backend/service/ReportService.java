package com.inventory.backend.service;

import com.inventory.backend.model.Product;
import com.inventory.backend.model.StockTransaction;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.StockTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final ProductRepository productRepository;
    private final StockTransactionRepository transactionRepository;

    public List<Map<String, Object>> getAbcClassification() {
        List<Product> products = productRepository.findAll().stream()
                .filter(p -> p.getStatus() != ProductStatus.DISCONTINUED)
                .collect(Collectors.toList());

        List<Map.Entry<Product, BigDecimal>> valued = products.stream()
                .map(p -> {
                    BigDecimal val = (p.getCostPrice() != null ? p.getCostPrice() : BigDecimal.ZERO)
                            .multiply(BigDecimal.valueOf(p.getStockQuantity() != null ? p.getStockQuantity() : 0));
                    return Map.entry(p, val);
                })
                .sorted(Map.Entry.<Product, BigDecimal>comparingByValue().reversed())
                .collect(Collectors.toList());

        BigDecimal totalVal = valued.stream().map(e -> e.getValue()).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        BigDecimal cumulative = BigDecimal.ZERO;
        List<Map<String, Object>> result = new ArrayList<>();

        for (Map.Entry<Product, BigDecimal> e : valued) {
            Product p = e.getKey();
            BigDecimal v = e.getValue();
            cumulative = cumulative.add(v);
            BigDecimal pct = totalVal.compareTo(BigDecimal.ZERO) > 0
                    ? cumulative.multiply(BigDecimal.valueOf(100)).divide(totalVal, 2, RoundingMode.HALF_UP)
                    : BigDecimal.valueOf(100);

            String tier = pct.compareTo(BigDecimal.valueOf(80)) <= 0 ? "A"
                    : pct.compareTo(BigDecimal.valueOf(95)) <= 0 ? "B" : "C";

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("productId", p.getId());
            row.put("sku", p.getSku());
            row.put("name", p.getName());
            row.put("stockQuantity", p.getStockQuantity());
            row.put("inventoryValue", v);
            row.put("cumulativePercent", pct);
            row.put("abcClass", tier);
            result.add(row);
        }
        return result;
    }

    public Map<String, Object> getAgingBands() {
        LocalDateTime now = LocalDateTime.now();
        int band0to30 = 0, band31to60 = 0, band61to90 = 0, band90Plus = 0;

        for (Product p : productRepository.findAll()) {
            if (p.getStockQuantity() == null || p.getStockQuantity() <= 0) continue;
            LocalDateTime ref = p.getUpdatedAt() != null ? p.getUpdatedAt() : p.getCreatedAt();
            long days = ref != null ? ChronoUnit.DAYS.between(ref, now) : 0;
            if (days <= 30) band0to30 += p.getStockQuantity();
            else if (days <= 60) band31to60 += p.getStockQuantity();
            else if (days <= 90) band61to90 += p.getStockQuantity();
            else band90Plus += p.getStockQuantity();
        }

        Map<String, Object> bands = new LinkedHashMap<>();
        bands.put("0_30_days", band0to30);
        bands.put("31_60_days", band31to60);
        bands.put("61_90_days", band61to90);
        bands.put("90_plus_days", band90Plus);
        return bands;
    }

    public List<Map<String, Object>> getShrinkageSummary() {
        Map<String, Integer> unitsByReason = new LinkedHashMap<>();
        Map<String, BigDecimal> costByReason = new LinkedHashMap<>();

        for (StockTransaction tx : transactionRepository.findAll()) {
            boolean isLoss = tx.getQuantityChanged() != null && tx.getQuantityChanged() < 0
                    && !"OUTBOUND_FULFILLMENT".equals(tx.getReferenceType())
                    && !"KIT_ASSEMBLY".equals(tx.getReferenceType());
            if (!isLoss && tx.getFinancialImpact() == null) continue;

            String reason = tx.getReasonCode() != null ? tx.getReasonCode().name() : "OTHER";
            int absQty = Math.abs(tx.getQuantityChanged() != null ? tx.getQuantityChanged() : 0);
            BigDecimal impact = tx.getFinancialImpact() != null
                    ? tx.getFinancialImpact()
                    : (tx.getProduct() != null && tx.getProduct().getCostPrice() != null
                        ? tx.getProduct().getCostPrice().multiply(BigDecimal.valueOf(absQty))
                        : BigDecimal.ZERO);

            unitsByReason.merge(reason, absQty, (a, b) -> a + b);
            costByReason.merge(reason, impact, (a, b) -> a.add(b));
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (String reason : unitsByReason.keySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("reasonCode", reason);
            row.put("unitsLost", unitsByReason.get(reason));
            row.put("financialImpact", costByReason.getOrDefault(reason, BigDecimal.ZERO));
            out.add(row);
        }
        return out;
    }

    public Map<String, Object> getTurnoverSummary() {
        List<Product> active = productRepository.findAll().stream()
                .filter(p -> p.getStatus() != ProductStatus.DISCONTINUED)
                .collect(Collectors.toList());

        int totalOnHand = active.stream().mapToInt(p -> p.getStockQuantity() != null ? p.getStockQuantity() : 0).sum();
        int totalOutbound = transactionRepository.findAll().stream()
                .filter(t -> t.getQuantityChanged() != null && t.getQuantityChanged() < 0)
                .mapToInt(t -> Math.abs(t.getQuantityChanged()))
                .sum();

        double turnoverRate = totalOnHand > 0 ? Math.round(((double) totalOutbound / totalOnHand) * 100.0) / 100.0 : 0.0;
        double daysOfCover = totalOutbound > 0 ? Math.round(((double) totalOnHand / (totalOutbound / 30.0)) * 10.0) / 10.0 : 999.0;

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalUnitsOnHand", totalOnHand);
        summary.put("totalOutboundUnits", totalOutbound);
        summary.put("turnoverRatio", turnoverRate);
        summary.put("estimatedDaysOfCover", daysOfCover);
        return summary;
    }
}
