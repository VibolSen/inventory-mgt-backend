package com.inventory.backend.service;

import com.inventory.backend.model.SystemSetting;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExternalAlertDispatcher {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Async
    public void dispatchAlertAsync(SystemSetting settings, String title, String message) {
        if (settings == null || !Boolean.TRUE.equals(settings.getEnableExternalAlerts())) return;
        dispatchAlertSync(settings, title, message);
    }

    public Map<String, String> dispatchAlertSync(SystemSetting settings, String title, String message) {
        Map<String, String> report = new LinkedHashMap<>();
        String fullText = "[Inventory IMS] " + title + "\n" + message;

        // 1. Slack Incoming Webhook
        if (settings.getSlackWebhookUrl() != null && !settings.getSlackWebhookUrl().isBlank()) {
            try {
                String payload = objectMapper.writeValueAsString(Map.of("text", fullText));
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(settings.getSlackWebhookUrl().trim()))
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                report.put("slack", resp.statusCode() >= 200 && resp.statusCode() < 300
                        ? "SENT (" + resp.statusCode() + ")" : "FAILED (" + resp.statusCode() + ")");
            } catch (Exception ex) {
                report.put("slack", "ERROR: " + ex.getMessage());
            }
        } else {
            report.put("slack", "NOT_CONFIGURED");
        }

        // 2. Telegram Bot API
        if (settings.getTelegramBotToken() != null && !settings.getTelegramBotToken().isBlank()
                && settings.getTelegramChatId() != null && !settings.getTelegramChatId().isBlank()) {
            try {
                String url = "https://api.telegram.org/bot" + settings.getTelegramBotToken().trim() + "/sendMessage";
                String payload = objectMapper.writeValueAsString(Map.of(
                        "chat_id", settings.getTelegramChatId().trim(),
                        "text", fullText
                ));
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                report.put("telegram", resp.statusCode() >= 200 && resp.statusCode() < 300
                        ? "SENT (" + resp.statusCode() + ")" : "FAILED (" + resp.statusCode() + ")");
            } catch (Exception ex) {
                report.put("telegram", "ERROR: " + ex.getMessage());
            }
        } else {
            report.put("telegram", "NOT_CONFIGURED");
        }

        // 3. Email Recipients (logged / ready for SMTP relay)
        if (settings.getAlertEmailRecipients() != null && !settings.getAlertEmailRecipients().isBlank()) {
            log.info("Email alert queued for [{}]: {} — {}", settings.getAlertEmailRecipients(), title, message);
            report.put("email", "QUEUED (" + settings.getAlertEmailRecipients() + ")");
        } else {
            report.put("email", "NOT_CONFIGURED");
        }

        return report;
    }
}
