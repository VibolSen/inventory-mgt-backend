package com.inventory.backend.service;

import com.inventory.backend.model.WebhookDeliveryLog;
import com.inventory.backend.model.WebhookSubscription;
import com.inventory.backend.repository.WebhookDeliveryLogRepository;
import com.inventory.backend.repository.WebhookSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class WebhookDispatcherService {

    private final WebhookSubscriptionRepository subscriptionRepository;
    private final WebhookDeliveryLogRepository deliveryLogRepository;
    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Async
    public void dispatchEvent(String eventType, Object payload) {
        List<WebhookSubscription> subs = subscriptionRepository.findByEventTypeAndActiveTrue(eventType);
        if (subs.isEmpty()) return;

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("event", eventType);
        envelope.put("timestamp", Instant.now().toString());
        envelope.put("data", payload);

        String body;
        try {
            body = objectMapper.writeValueAsString(envelope);
        } catch (Exception ex) {
            log.warn("Failed to serialize webhook payload for {}: {}", eventType, ex.getMessage());
            return;
        }

        for (WebhookSubscription sub : subs) {
            deliverWithRetry(sub, eventType, body);
        }
    }

    private void deliverWithRetry(WebhookSubscription sub, String eventType, String body) {
        int maxAttempts = 2;
        Integer statusCode = null;
        String errMsg = null;
        boolean ok = false;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                        .uri(URI.create(sub.getTargetUrl()))
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", "application/json")
                        .header("X-Inventory-Event", eventType)
                        .POST(HttpRequest.BodyPublishers.ofString(body));

                if (sub.getSecretToken() != null && !sub.getSecretToken().isBlank()) {
                    reqBuilder.header("X-Webhook-Signature", "sha256=" + computeHmacSha256(sub.getSecretToken(), body));
                }

                HttpResponse<String> resp = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
                statusCode = resp.statusCode();
                if (statusCode >= 200 && statusCode < 300) {
                    ok = true;
                    errMsg = null;
                    break;
                } else {
                    errMsg = "HTTP " + statusCode;
                }
            } catch (Exception ex) {
                errMsg = ex.getMessage();
            }
        }

        deliveryLogRepository.save(WebhookDeliveryLog.builder()
                .subscriptionId(sub.getId())
                .eventType(eventType)
                .targetUrl(sub.getTargetUrl())
                .httpStatus(statusCode)
                .success(ok)
                .errorMessage(errMsg != null && errMsg.length() > 480 ? errMsg.substring(0, 480) : errMsg)
                .build());
    }

    public String computeHmacSha256(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to compute HMAC-SHA256", ex);
        }
    }

    public List<WebhookDeliveryLog> getRecentDeliveries() {
        return deliveryLogRepository.findTop50ByOrderByDeliveredAtDesc();
    }
}
