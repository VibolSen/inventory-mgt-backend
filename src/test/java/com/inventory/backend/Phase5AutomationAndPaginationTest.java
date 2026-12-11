package com.inventory.backend;

import com.inventory.backend.dto.PagedResponse;
import com.inventory.backend.dto.ProductDTO;
import com.inventory.backend.dto.StockTransactionDTO;
import com.inventory.backend.service.ProductService;
import com.inventory.backend.service.StockService;
import com.inventory.backend.service.WebhookDispatcherService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class Phase5AutomationAndPaginationTest {

    @Autowired
    private WebhookDispatcherService webhookDispatcherService;

    @Autowired
    private ProductService productService;

    @Autowired
    private StockService stockService;

    @Test
    void hmacSignatureAndServerSidePaginationWork() {
        String sig1 = webhookDispatcherService.computeHmacSha256("super-secret", "{\"event\":\"STOCK_CHANGED\"}");
        String sig2 = webhookDispatcherService.computeHmacSha256("super-secret", "{\"event\":\"STOCK_CHANGED\"}");
        assertNotNull(sig1);
        assertEquals(64, sig1.length()); // SHA-256 hex length
        assertEquals(sig1, sig2);

        PagedResponse<ProductDTO> prodPage = productService.getProductsPaged(0, 5, "name", "asc");
        assertEquals(0, prodPage.getPage());
        assertEquals(5, prodPage.getSize());
        assertTrue(prodPage.getContent().size() <= 5);

        PagedResponse<StockTransactionDTO> txPage = stockService.getTransactionsPaged(0, 10);
        assertEquals(0, txPage.getPage());
        assertTrue(txPage.getContent().size() <= 10);
    }
}
