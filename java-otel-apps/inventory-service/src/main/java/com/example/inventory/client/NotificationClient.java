package com.example.inventory.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
public class NotificationClient {

    private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);

    private final RestTemplate restTemplate;
    private final String notificationBaseUrl;

    public NotificationClient(RestTemplate restTemplate,
                              @Value("${services.notification.url}") String notificationBaseUrl) {
        this.restTemplate = restTemplate;
        this.notificationBaseUrl = notificationBaseUrl;
    }

    public void sendLowStockAlert(String productId, int currentStock, int threshold) {
        String url = notificationBaseUrl + "/notifications";
        Map<String, Object> payload = Map.of(
                "type", "LOW_STOCK",
                "productId", productId,
                "message", String.format("Stock for %s is low: %d units remaining (threshold: %d)", productId, currentStock, threshold),
                "severity", "WARNING"
        );
        log.info("Sending low-stock alert for product={} stock={}", productId, currentStock);
        try {
            restTemplate.postForEntity(url, payload, Map.class);
        } catch (Exception e) {
            log.warn("Failed to send low-stock alert for product={}: {}", productId, e.getMessage());
        }
    }
}
