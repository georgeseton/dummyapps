package com.example.order.service;

import com.example.order.client.InventoryClient;
import com.example.order.model.Order;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.Meter;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final InventoryClient inventoryClient;
    private final Map<String, Order> orders = new ConcurrentHashMap<>();

    private final Tracer tracer;
    private final LongCounter ordersCreatedCounter;
    private final LongCounter ordersFailedCounter;

    private static final String[] PRODUCT_IDS = {"PROD-001", "PROD-002", "PROD-003", "PROD-004"};
    private static final String[] CUSTOMER_IDS = {"CUST-A", "CUST-B", "CUST-C"};

    public OrderService(InventoryClient inventoryClient) {
        this.inventoryClient = inventoryClient;

        // Initialise after agent has set up GlobalOpenTelemetry
        this.tracer = GlobalOpenTelemetry.getTracer("abc1_order-service-demo", "1.0.0");

        Meter meter = GlobalOpenTelemetry.getMeter("abc1_order-service-demo");
        this.ordersCreatedCounter = meter.counterBuilder("orders.created")
                .setDescription("Total orders successfully created")
                .setUnit("orders")
                .build();
        this.ordersFailedCounter = meter.counterBuilder("orders.failed")
                .setDescription("Total orders that failed due to insufficient stock")
                .setUnit("orders")
                .build();

        // Seed a few initial orders
        seedOrders();
    }

    private void seedOrders() {
        for (int i = 0; i < 5; i++) {
            String productId = PRODUCT_IDS[i % PRODUCT_IDS.length];
            Order o = new Order("ORD-SEED-" + i, "CUST-A", productId, 1 + i, "PENDING");
            orders.put(o.getOrderId(), o);
        }
    }

    public List<Order> getAllOrders() {
        return new ArrayList<>(orders.values());
    }

    public Order getOrder(String orderId) {
        return orders.get(orderId);
    }

    @WithSpan("order.create")
    public Order createOrder(String customerId, String productId, int quantity) {
        Span span = Span.current();
        span.setAttribute("order.customer_id", customerId);
        span.setAttribute("order.product_id", productId);
        span.setAttribute("order.quantity", quantity);

        log.info("Creating order for customer={} product={} qty={}", customerId, productId, quantity);

        int stock = inventoryClient.checkStock(productId);
        span.setAttribute("inventory.stock_level", stock);

        if (stock >= 0 && stock < quantity) {
            span.setStatus(StatusCode.ERROR, "Insufficient stock");
            ordersFailedCounter.add(1);
            log.warn("Order rejected: insufficient stock for product={}, stock={}, requested={}", productId, stock, quantity);
            throw new IllegalStateException("Insufficient stock for product " + productId);
        }

        String orderId = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Order order = new Order(orderId, customerId, productId, quantity, "CONFIRMED");
        orders.put(orderId, order);

        ordersCreatedCounter.add(1);
        span.setAttribute("order.id", orderId);
        log.info("Order created: orderId={} status=CONFIRMED", orderId);
        return order;
    }

    @WithSpan("order.process-batch")
    @Scheduled(fixedDelayString = "${app.scheduler.order-process-delay-ms:45000}")
    public void processPendingOrders() {
        Span span = Span.current();
        List<Order> pending = orders.values().stream()
                .filter(o -> "PENDING".equals(o.getStatus()))
                .toList();

        span.setAttribute("batch.pending_count", pending.size());
        log.info("Processing {} pending orders", pending.size());

        for (Order order : pending) {
            Span childSpan = tracer.spanBuilder("order.fulfill")
                    .setAttribute("order.id", order.getOrderId())
                    .setAttribute("order.product_id", order.getProductId())
                    .startSpan();
            try (Scope scope = childSpan.makeCurrent()) {
                int stock = inventoryClient.checkStock(order.getProductId());
                if (stock > 0) {
                    order.setStatus("FULFILLED");
                    log.info("Fulfilled order={}", order.getOrderId());
                } else {
                    order.setStatus("BACKORDERED");
                    log.warn("Backlogged order={} due to no stock", order.getOrderId());
                }
            } finally {
                childSpan.end();
            }
        }
    }
}
