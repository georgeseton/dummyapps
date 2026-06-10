package com.example.inventory.service;

import com.example.inventory.client.NotificationClient;
import com.example.inventory.model.InventoryItem;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.Meter;
import io.opentelemetry.api.metrics.ObservableLongGauge;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final NotificationClient notificationClient;
    private final Map<String, InventoryItem> inventory = new ConcurrentHashMap<>();
    private final Random random = new Random();

    private final LongCounter stockChecksCounter;
    private final LongCounter lowStockAlertsCounter;
    @SuppressWarnings("unused")
    private final ObservableLongGauge totalStockGauge;

    public InventoryService(NotificationClient notificationClient) {
        this.notificationClient = notificationClient;

        Meter meter = GlobalOpenTelemetry.getMeter("abc1_inventory-service-demo");
        this.stockChecksCounter = meter.counterBuilder("inventory.stock_checks")
                .setDescription("Number of stock level checks performed")
                .setUnit("checks")
                .build();
        this.lowStockAlertsCounter = meter.counterBuilder("inventory.low_stock_alerts")
                .setDescription("Number of low-stock alerts sent")
                .setUnit("alerts")
                .build();
        this.totalStockGauge = meter.gaugeBuilder("inventory.total_stock")
                .ofLongs()
                .setDescription("Total units across all products")
                .setUnit("units")
                .buildWithCallback(obs -> {
                    long total = inventory.values().stream().mapToLong(InventoryItem::getQuantity).sum();
                    obs.record(total);
                });

        seedInventory();
    }

    private void seedInventory() {
        inventory.put("PROD-001", new InventoryItem("PROD-001", "Widget Alpha",   150, 20));
        inventory.put("PROD-002", new InventoryItem("PROD-002", "Widget Beta",     42, 15));
        inventory.put("PROD-003", new InventoryItem("PROD-003", "Gadget Gamma",    8,  10));
        inventory.put("PROD-004", new InventoryItem("PROD-004", "Gadget Delta",    200, 25));
    }

    public List<InventoryItem> getAllItems() {
        return new ArrayList<>(inventory.values());
    }

    @WithSpan("inventory.check-stock")
    public InventoryItem checkStock(String productId) {
        Span span = Span.current();
        span.setAttribute("product.id", productId);

        InventoryItem item = inventory.get(productId);
        if (item == null) {
            log.warn("Product not found in inventory: productId={}", productId);
            span.setAttribute("inventory.found", false);
            return null;
        }

        stockChecksCounter.add(1);
        span.setAttribute("inventory.found", true);
        span.setAttribute("inventory.quantity", item.getQuantity());
        span.setAttribute("product.name", item.getProductName());
        log.info("Stock check: productId={} quantity={} belowThreshold={}",
                productId, item.getQuantity(), item.isBelowReorderThreshold());

        if (item.isBelowReorderThreshold()) {
            sendLowStockAlertIfNeeded(item);
        }

        return item;
    }

    @WithSpan("inventory.send-low-stock-alert")
    private void sendLowStockAlertIfNeeded(InventoryItem item) {
        Span.current().setAttribute("product.id", item.getProductId());
        log.warn("Low stock detected: productId={} quantity={} threshold={}",
                item.getProductId(), item.getQuantity(), item.getReorderThreshold());
        notificationClient.sendLowStockAlert(item.getProductId(), item.getQuantity(), item.getReorderThreshold());
        lowStockAlertsCounter.add(1);
    }

    @WithSpan("inventory.replenish-batch")
    @Scheduled(fixedDelayString = "${app.scheduler.replenish-delay-ms:60000}")
    public void replenishInventory() {
        Span span = Span.current();
        int replenished = 0;

        for (InventoryItem item : inventory.values()) {
            if (item.isBelowReorderThreshold()) {
                int added = 20 + random.nextInt(30);
                item.setQuantity(item.getQuantity() + added);
                log.info("Replenished productId={} added={} newQty={}", item.getProductId(), added, item.getQuantity());
                replenished++;
            }
        }

        span.setAttribute("batch.replenished_count", replenished);
        log.info("Replenishment run complete: {} products restocked", replenished);
    }
}
