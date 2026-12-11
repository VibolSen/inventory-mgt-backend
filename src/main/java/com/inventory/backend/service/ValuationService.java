package com.inventory.backend.service;

import com.inventory.backend.dto.GlJournalEntryDTO;
import com.inventory.backend.dto.ValuationSummaryDTO;
import com.inventory.backend.model.Product;
import com.inventory.backend.model.ShipmentReceipt;
import com.inventory.backend.model.StockTransaction;
import com.inventory.backend.model.enums.ProductStatus;
import com.inventory.backend.model.enums.TransactionType;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.repository.ShipmentReceiptRepository;
import com.inventory.backend.repository.StockTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ValuationService {

    private final ProductRepository productRepository;
    private final ShipmentReceiptRepository receiptRepository;
    private final StockTransactionRepository transactionRepository;

    public ValuationSummaryDTO getValuationSummary() {
        List<Product> products = productRepository.findAll().stream()
                .filter(p -> p.getStatus() != ProductStatus.DISCONTINUED)
                .collect(Collectors.toList());

        Map<Long, List<ShipmentReceipt>> receiptsByProduct = receiptRepository.findAll().stream()
                .filter(r -> r.getProduct() != null && r.getReceivedQuantity() != null && r.getReceivedQuantity() > 0)
                .collect(Collectors.groupingBy(r -> r.getProduct().getId()));

        BigDecimal totalFifo = BigDecimal.ZERO;
        BigDecimal totalWac = BigDecimal.ZERO;
        BigDecimal totalRetail = BigDecimal.ZERO;
        int totalUnits = 0;

        List<ValuationSummaryDTO.SkuValuationDTO> skuRows = new ArrayList<>();

        for (Product p : products) {
            int qty = p.getStockQuantity() != null ? p.getStockQuantity() : 0;
            BigDecimal fallbackCost = p.getCostPrice() != null ? p.getCostPrice() : BigDecimal.ZERO;
            BigDecimal unitPrice = p.getUnitPrice() != null ? p.getUnitPrice() : BigDecimal.ZERO;

            List<ShipmentReceipt> layers = new ArrayList<>(receiptsByProduct.getOrDefault(p.getId(), List.of()));
            // Sort newest first for FIFO remaining stock valuation (oldest units were consumed first)
            layers.sort(Comparator.comparing(
                    r -> r.getReceivedAt(),
                    Comparator.nullsLast(Comparator.reverseOrder())));

            // Weighted Average Cost (WAC)
            BigDecimal wacUnit = fallbackCost;
            if (!layers.isEmpty()) {
                BigDecimal sumCost = BigDecimal.ZERO;
                int sumQty = 0;
                for (ShipmentReceipt r : layers) {
                    BigDecimal rc = r.getUnitCost() != null ? r.getUnitCost() : fallbackCost;
                    sumCost = sumCost.add(rc.multiply(BigDecimal.valueOf(r.getReceivedQuantity())));
                    sumQty += r.getReceivedQuantity();
                }
                if (sumQty > 0) {
                    wacUnit = sumCost.divide(BigDecimal.valueOf(sumQty), 2, RoundingMode.HALF_UP);
                }
            }
            BigDecimal wacVal = wacUnit.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);

            // FIFO Remaining Inventory Value
            BigDecimal fifoVal = BigDecimal.ZERO;
            int remaining = qty;
            for (ShipmentReceipt r : layers) {
                if (remaining <= 0) break;
                int take = Math.min(remaining, r.getReceivedQuantity());
                BigDecimal rc = r.getUnitCost() != null ? r.getUnitCost() : fallbackCost;
                fifoVal = fifoVal.add(rc.multiply(BigDecimal.valueOf(take)));
                remaining -= take;
            }
            if (remaining > 0) {
                fifoVal = fifoVal.add(fallbackCost.multiply(BigDecimal.valueOf(remaining)));
            }
            fifoVal = fifoVal.setScale(2, RoundingMode.HALF_UP);

            BigDecimal retailVal = unitPrice.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);

            totalFifo = totalFifo.add(fifoVal);
            totalWac = totalWac.add(wacVal);
            totalRetail = totalRetail.add(retailVal);
            totalUnits += qty;

            skuRows.add(ValuationSummaryDTO.SkuValuationDTO.builder()
                    .productId(p.getId())
                    .sku(p.getSku())
                    .name(p.getName())
                    .onHandQty(qty)
                    .wacUnitCost(wacUnit)
                    .wacTotalValue(wacVal)
                    .fifoTotalValue(fifoVal)
                    .retailTotalValue(retailVal)
                    .build());
        }

        skuRows.sort(Comparator.comparing((ValuationSummaryDTO.SkuValuationDTO row) -> row.getFifoTotalValue()).reversed());

        return ValuationSummaryDTO.builder()
                .totalFifoValue(totalFifo)
                .totalWacValue(totalWac)
                .totalRetailValue(totalRetail)
                .unrealizedGrossMargin(totalRetail.subtract(totalWac))
                .totalUnitsOnHand(totalUnits)
                .items(skuRows)
                .build();
    }

    public List<GlJournalEntryDTO> getGlJournalEntries() {
        List<StockTransaction> txs = transactionRepository.findAllByOrderByCreatedAtDesc();
        List<GlJournalEntryDTO> entries = new ArrayList<>();

        for (StockTransaction tx : txs) {
            if (tx.getProduct() == null) continue;
            BigDecimal cost = tx.getProduct().getCostPrice() != null ? tx.getProduct().getCostPrice() : BigDecimal.ZERO;
            int absQty = Math.abs(tx.getQuantityChanged() != null ? tx.getQuantityChanged() : 0);
            BigDecimal amount = tx.getFinancialImpact() != null && tx.getFinancialImpact().compareTo(BigDecimal.ZERO) > 0
                    ? tx.getFinancialImpact()
                    : cost.multiply(BigDecimal.valueOf(absQty));

            if (amount.compareTo(BigDecimal.ZERO) <= 0) continue;

            String ref = tx.getReferenceId() != null ? tx.getReferenceId() : ("TX-" + tx.getId());
            String memo = tx.getProduct().getSku() + " (" + tx.getType() + ")";

            if (tx.getType() == TransactionType.RECEIVING) {
                entries.add(GlJournalEntryDTO.builder()
                        .entryDate(tx.getCreatedAt()).reference(ref)
                        .accountCode("1200").accountName("Inventory Asset")
                        .debit(amount).credit(BigDecimal.ZERO).memo("Receipt: " + memo).build());
                entries.add(GlJournalEntryDTO.builder()
                        .entryDate(tx.getCreatedAt()).reference(ref)
                        .accountCode("2000").accountName("Accounts Payable")
                        .debit(BigDecimal.ZERO).credit(amount).memo("Receipt: " + memo).build());
            } else if ("OUTBOUND_FULFILLMENT".equals(tx.getReferenceType()) || tx.getType() == TransactionType.SALE) {
                entries.add(GlJournalEntryDTO.builder()
                        .entryDate(tx.getCreatedAt()).reference(ref)
                        .accountCode("5000").accountName("Cost of Goods Sold (COGS)")
                        .debit(amount).credit(BigDecimal.ZERO).memo("COGS: " + memo).build());
                entries.add(GlJournalEntryDTO.builder()
                        .entryDate(tx.getCreatedAt()).reference(ref)
                        .accountCode("1200").accountName("Inventory Asset")
                        .debit(BigDecimal.ZERO).credit(amount).memo("COGS: " + memo).build());
            } else if (tx.getType() == TransactionType.DAMAGE || (tx.getQuantityChanged() != null && tx.getQuantityChanged() < 0)) {
                entries.add(GlJournalEntryDTO.builder()
                        .entryDate(tx.getCreatedAt()).reference(ref)
                        .accountCode("5200").accountName("Inventory Shrinkage / Write-Off")
                        .debit(amount).credit(BigDecimal.ZERO).memo("Adjustment: " + memo).build());
                entries.add(GlJournalEntryDTO.builder()
                        .entryDate(tx.getCreatedAt()).reference(ref)
                        .accountCode("1200").accountName("Inventory Asset")
                        .debit(BigDecimal.ZERO).credit(amount).memo("Adjustment: " + memo).build());
            }
        }
        return entries;
    }

    public String exportGlCsv() {
        StringBuilder sb = new StringBuilder("entryDate,reference,accountCode,accountName,debit,credit,memo\n");
        for (GlJournalEntryDTO e : getGlJournalEntries()) {
            sb.append(e.getEntryDate() != null ? e.getEntryDate() : "").append(',')
                    .append(escapeCsv(e.getReference())).append(',')
                    .append(escapeCsv(e.getAccountCode())).append(',')
                    .append(escapeCsv(e.getAccountName())).append(',')
                    .append(e.getDebit()).append(',')
                    .append(e.getCredit()).append(',')
                    .append(escapeCsv(e.getMemo())).append('\n');
        }
        return sb.toString();
    }

    private String escapeCsv(String v) {
        if (v == null) return "";
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
