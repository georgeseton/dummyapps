package com.example.order.controller;

import com.example.order.model.Order;
import com.example.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public List<Order> listOrders() {
        log.info("Listing all orders");
        return orderService.getAllOrders();
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<Order> getOrder(@PathVariable String orderId) {
        log.info("Fetching order orderId={}", orderId);
        Order order = orderService.getOrder(orderId);
        if (order == null) {
            log.warn("Order not found orderId={}", orderId);
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(order);
    }

    @PostMapping
    public ResponseEntity<?> createOrder(@RequestBody Map<String, Object> body) {
        String customerId = (String) body.getOrDefault("customerId", "CUST-UNKNOWN");
        String productId  = (String) body.getOrDefault("productId", "PROD-001");
        int    quantity   = ((Number) body.getOrDefault("quantity", 1)).intValue();

        log.info("Received create-order request customer={} product={} qty={}", customerId, productId, quantity);
        try {
            Order order = orderService.createOrder(customerId, productId, quantity);
            return ResponseEntity.ok(order);
        } catch (IllegalStateException e) {
            log.error("Order creation failed: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
