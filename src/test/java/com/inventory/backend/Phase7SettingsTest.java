package com.inventory.backend;

import com.inventory.backend.model.SystemSetting;
import com.inventory.backend.service.SettingsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase7SettingsTest {

    @Autowired
    private SettingsService settingsService;

    @Test
    void loadsDefaultsAndPersistsSystemSettings() {
        SystemSetting defaults = settingsService.getSettings();
        assertNotNull(defaults.getId());
        assertEquals("USD", defaults.getDefaultCurrency());

        SystemSetting updated = settingsService.updateSettings(SystemSetting.builder()
                .companyName("Acme Logistics Co.")
                .defaultCurrency("KHR")
                .adjustmentApprovalThreshold(new BigDecimal("750.00"))
                .expiryWarningDays(45)
                .build());

        assertEquals("Acme Logistics Co.", updated.getCompanyName());
        assertEquals("KHR", updated.getDefaultCurrency());
        assertEquals(new BigDecimal("750.00"), updated.getAdjustmentApprovalThreshold());
        assertEquals(45, updated.getExpiryWarningDays());
    }
}
