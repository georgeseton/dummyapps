package com.example.order.model;

import java.time.Instant;

public class Order {
    private String orderId;
    private String customerId;
    private String productId;
    private int quantity;
    private String status;
    private Instant createdAt;

    public Order(String orderId, String customerId, String productId, int quantity, String status) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.productId = productId;
        this.quantity = quantity;
        this.status = status;
        this.createdAt = Instant.now();
    }

    public String getOrderId() { return orderId; }
    public String getCustomerId() { return customerId; }
    public String getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setStatus(String status) { this.status = status; }
}
