package com.inventory.backend.config;

import com.inventory.backend.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class InventoryScheduledJobs {

    private final NotificationService notificationService;

    @Value("${inventory.alerts.scheduled-enabled:true}")
    private boolean scheduledEnabled;

    @Scheduled(
            fixedDelayString = "${inventory.alerts.scan-interval-ms:3600000}",
            initialDelayString = "${inventory.alerts.initial-delay-ms:60000}"
    )
    public void runScheduledAlertScan() {
        if (!scheduledEnabled) return;
        try {
            int created = notificationService.runProactiveAlertScan(30);
            if (created > 0) {
                log.info("Scheduled proactive alert scan generated {} new alert(s).", created);
            }
        } catch (Exception ex) {
            log.warn("Scheduled proactive alert scan failed: {}", ex.getMessage());
        }
    }
}
