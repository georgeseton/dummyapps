package com.example.notification.model;

import java.time.Instant;
import java.util.UUID;

public class Notification {
    private final String id;
    private final String type;
    private final String productId;
    private final String message;
    private final String severity;
    private final Instant receivedAt;
    private String status;

    public Notification(String type, String productId, String message, String severity) {
        this.id = "NOTIF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.type = type;
        this.productId = productId;
        this.message = message;
        this.severity = severity;
        this.receivedAt = Instant.now();
        this.status = "RECEIVED";
    }

    public String getId() { return id; }
    public String getType() { return type; }
    public String getProductId() { return productId; }
    public String getMessage() { return message; }
    public String getSeverity() { return severity; }
    public Instant getReceivedAt() { return receivedAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
