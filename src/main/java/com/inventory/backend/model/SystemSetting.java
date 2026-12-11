package com.inventory.backend.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "system_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_name", nullable = false, length = 150)
    @Builder.Default
    private String companyName = "Inventory IMS";

    @Column(name = "company_email", length = 150)
    @Builder.Default
    private String companyEmail = "ops@inventory-ims.local";

    @Column(name = "company_phone", length = 50)
    @Builder.Default
    private String companyPhone = "+855 12 000 000";

    @Column(name = "company_address", length = 300)
    @Builder.Default
    private String companyAddress = "Phnom Penh, Cambodia";

    @Column(name = "default_currency", nullable = false, length = 10)
    @Builder.Default
    private String defaultCurrency = "USD";

    @Column(name = "default_timezone", nullable = false, length = 60)
    @Builder.Default
    private String defaultTimezone = "Asia/Phnom_Penh";

    @Column(name = "low_stock_threshold_default", nullable = false)
    @Builder.Default
    private Integer lowStockThresholdDefault = 5;

    @Column(name = "adjustment_approval_threshold", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal adjustmentApprovalThreshold = new BigDecimal("500.00");

    @Column(name = "expiry_warning_days", nullable = false)
    @Builder.Default
    private Integer expiryWarningDays = 30;

    @Column(name = "enable_scheduled_alerts", nullable = false)
    @Builder.Default
    private Boolean enableScheduledAlerts = true;

    @Column(name = "enable_blind_cycle_counts", nullable = false)
    @Builder.Default
    private Boolean enableBlindCycleCounts = true;

    @Column(name = "enable_external_alerts", nullable = false)
    @Builder.Default
    private Boolean enableExternalAlerts = false;

    @Column(name = "alert_email_recipients", length = 500)
    private String alertEmailRecipients;

    @Column(name = "slack_webhook_url", length = 500)
    private String slackWebhookUrl;

    @Column(name = "telegram_bot_token", length = 200)
    private String telegramBotToken;

    @Column(name = "telegram_chat_id", length = 100)
    private String telegramChatId;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
