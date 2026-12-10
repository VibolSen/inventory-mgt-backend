package com.inventory.backend.service;

import com.inventory.backend.exception.ResourceNotFoundException;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.Shipment;
import com.inventory.backend.model.ShipmentItem;
import com.inventory.backend.model.StockTransaction;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.ShipmentRepository;
import com.inventory.backend.repository.StockTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ForecastingLandedCostService {

    private final ProductRepository productRepository;
    private final StockTransactionRepository transactionRepository;
    private final ShipmentRepository shipmentRepository;

    public List<Map<String, Object>> getDemandForecast(int lookbackDays) {
        int days = Math.max(1, lookbackDays);
        LocalDateTime since = LocalDateTime.now().minusDays(days);

        Map<Long, Integer> outboundByProduct = new HashMap<>();
        for (StockTransaction tx : transactionRepository.findAll()) {
            if (tx.getProduct() == null || tx.getQuantityChanged() == null || tx.getQuantityChanged() >= 0) continue;
            if (tx.getCreatedAt() != null && tx.getCreatedAt().isBefore(since)) continue;
            outboundByProduct.merge(tx.getProduct().getId(), Math.abs(tx.getQuantityChanged()), Integer::sum);
        }

        List<Map<String, Object>> results = new ArrayList<>();
        for (Product p : productRepository.findAll()) {
            if (p.getStatus() == ProductStatus.DISCONTINUED) continue;
            int consumed = outboundByProduct.getOrDefault(p.getId(), 0);
            double avgDaily = (double) consumed / days;
            int leadDays = p.getLeadTimeDays() != null ? p.getLeadTimeDays() : 7;
            int current = p.getStockQuantity() != null ? p.getStockQuantity() : 0;

            int recReorder = Math.max(p.getMinStockLevel() != null ? p.getMinStockLevel() : 5,
                    (int) Math.ceil(avgDaily * leadDays * 1.25));
            int recMax = Math.max(recReorder * 2, (int) Math.ceil(avgDaily * (leadDays + 30)));
            double daysOfCover = avgDaily > 0 ? Math.round((current / avgDaily) * 10.0) / 10.0 : 999.0;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("productId", p.getId());
            row.put("sku", p.getSku());
            row.put("name", p.getName());
            row.put("currentStock", current);
            row.put("consumedInWindow", consumed);
            row.put("avgDailyUsage", Math.round(avgDaily * 100.0) / 100.0);
            row.put("daysOfCover", daysOfCover);
            row.put("leadTimeDays", leadDays);
            row.put("recommendedReorderPoint", recReorder);
            row.put("recommendedMaxStock", recMax);
            results.add(row);
        }

        results.sort(Comparator.comparingDouble(r -> (Double) r.get("daysOfCover")));
        return results;
    }

    @Transactional
    public Map<String, Object> calculateAndApplyLandedCost(
            Long shipmentId,
            String currency,
            BigDecimal exchangeRate,
            BigDecimal freightCost,
            BigDecimal customsDuty,
            BigDecimal insuranceCost) {

        Shipment shipment = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Shipment not found: " + shipmentId));

        BigDecimal rate = (exchangeRate != null && exchangeRate.compareTo(BigDecimal.ZERO) > 0)
                ? exchangeRate : BigDecimal.ONE;
        BigDecimal freight = freightCost != null ? freightCost : BigDecimal.ZERO;
        BigDecimal duty = customsDuty != null ? customsDuty : BigDecimal.ZERO;
        BigDecimal ins = insuranceCost != null ? insuranceCost : BigDecimal.ZERO;

        shipment.setCurrency(currency != null && !currency.isBlank() ? currency.trim().toUpperCase() : "USD");
        shipment.setExchangeRate(rate);
        shipment.setFreightCost(freight);
        shipment.setCustomsDuty(duty);
        shipment.setInsuranceCost(ins);
        shipmentRepository.save(shipment);

        BigDecimal extraChargesBase = freight.add(duty).add(ins).multiply(rate);
        int totalQty = shipment.getItems().stream()
                .mapToInt(i -> i.getOrderedQuantity() != null ? i.getOrderedQuantity() : 0)
                .sum();
        BigDecimal extraPerUnit = totalQty > 0
                ? extraChargesBase.divide(BigDecimal.valueOf(totalQty), 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<Map<String, Object>> lineBreakdowns = shipment.getItems().stream()
                .map(item -> {
                    BigDecimal baseUnit = (item.getUnitCost() != null ? item.getUnitCost() : BigDecimal.ZERO)
                            .multiply(rate);
                    BigDecimal landedUnit = baseUnit.add(extraPerUnit).setScale(2, RoundingMode.HALF_UP);
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("productId", item.getProduct().getId());
                    m.put("sku", item.getProduct().getSku());
                    m.put("name", item.getProduct().getName());
                    m.put("orderedQuantity", item.getOrderedQuantity());
                    m.put("baseUnitCost", baseUnit.setScale(2, RoundingMode.HALF_UP));
                    m.put("allocatedExtraPerUnit", extraPerUnit.setScale(2, RoundingMode.HALF_UP));
                    m.put("landedUnitCost", landedUnit);
                    return m;
                })
                .collect(Collectors.toList());

        BigDecimal baseGoodsCost = (shipment.getTotalCost() != null ? shipment.getTotalCost() : BigDecimal.ZERO)
                .multiply(rate).setScale(2, RoundingMode.HALF_UP);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("shipmentId", shipment.getId());
        out.put("shipmentNumber", shipment.getShipmentNumber());
        out.put("currency", shipment.getCurrency());
        out.put("exchangeRate", rate);
        out.put("baseGoodsCost", baseGoodsCost);
        out.put("totalExtraChargesBase", extraChargesBase.setScale(2, RoundingMode.HALF_UP));
        out.put("totalLandedCost", baseGoodsCost.add(extraChargesBase).setScale(2, RoundingMode.HALF_UP));
        out.put("items", lineBreakdowns);
        return out;
    }
}
