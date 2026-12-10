package com.inventory.backend;

import com.inventory.backend.dto.ValuationSummaryDTO;
import com.inventory.backend.model.Category;
import com.inventory.backend.model.Product;
import com.inventory.backend.repository.CategoryRepository;
import com.inventory.backend.repository.ProductRepository;
import com.inventory.backend.service.ReportService;
import com.inventory.backend.service.ValuationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase3ValuationAndReportsTest {

    @Autowired
    private ValuationService valuationService;

    @Autowired
    private ReportService reportService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    void computesValuationAbcAndGlExport() {
        Category cat = categoryRepository.save(Category.builder().name("Val Cat").description("Test").build());
        productRepository.save(Product.builder()
                .sku("VAL-HIGH").name("Enterprise Server").unitPrice(new BigDecimal("2000.00"))
                .costPrice(new BigDecimal("1200.00")).stockQuantity(5).minStockLevel(1).category(cat).build());
        productRepository.save(Product.builder()
                .sku("VAL-LOW").name("Patch Cord").unitPrice(new BigDecimal("5.00"))
                .costPrice(new BigDecimal("2.00")).stockQuantity(10).minStockLevel(5).category(cat).build());

        ValuationSummaryDTO summary = valuationService.getValuationSummary();
        assertTrue(summary.getTotalFifoValue().compareTo(new BigDecimal("6020.00")) >= 0);
        assertTrue(summary.getUnrealizedGrossMargin().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(valuationService.exportGlCsv().startsWith("entryDate,reference,accountCode"));

        List<Map<String, Object>> abc = reportService.getAbcClassification();
        assertFalse(abc.isEmpty());
        assertNotNull(reportService.getAgingBands().get("0_30_days"));
        assertNotNull(reportService.getTurnoverSummary().get("totalUnitsOnHand"));
    }
}
