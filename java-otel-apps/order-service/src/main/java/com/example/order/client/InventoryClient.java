package com.example.order.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
public class InventoryClient {

    private static final Logger log = LoggerFactory.getLogger(InventoryClient.class);

    private final RestTemplate restTemplate;
    private final String inventoryBaseUrl;

    public InventoryClient(RestTemplate restTemplate,
                           @Value("${services.inventory.url}") String inventoryBaseUrl) {
        this.restTemplate = restTemplate;
        this.inventoryBaseUrl = inventoryBaseUrl;
    }

    @SuppressWarnings("unchecked")
    public int checkStock(String productId) {
        String url = inventoryBaseUrl + "/inventory/" + productId;
        log.info("Checking stock for product={} at url={}", productId, url);
        try {
            Map<String, Object> response = restTemplate.getForObject(url, Map.class);
            if (response != null && response.containsKey("quantity")) {
                return ((Number) response.get("quantity")).intValue();
            }
        } catch (Exception e) {
            log.warn("Failed to check stock for product={}: {}", productId, e.getMessage());
        }
        return -1;
    }
}
