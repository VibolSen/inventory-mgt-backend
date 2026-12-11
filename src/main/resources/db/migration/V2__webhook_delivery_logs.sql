-- Phase 5: Webhook delivery logs table for async HTTP webhook tracking
CREATE TABLE IF NOT EXISTS webhook_delivery_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    subscription_id BIGINT NOT NULL,
    event_type VARCHAR(60) NOT NULL,
    target_url VARCHAR(500) NOT NULL,
    http_status INT NULL,
    success BIT(1) NOT NULL,
    error_message VARCHAR(500) NULL,
    delivered_at DATETIME(6) NULL,
    INDEX idx_webhook_delivery_sub (subscription_id),
    INDEX idx_webhook_delivery_time (delivered_at)
);
