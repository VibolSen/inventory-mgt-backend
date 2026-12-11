package com.inventory.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WebhookSubscriptionDTO {
    private Long id;
    private String name;
    private String targetUrl;
    private String eventType;
    private boolean secretConfigured;
    private boolean active;
    private LocalDateTime createdAt;
}
