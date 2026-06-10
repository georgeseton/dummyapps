package com.example.inventory.model;

public class InventoryItem {
    private String productId;
    private String productName;
    private int quantity;
    private int reorderThreshold;

    public InventoryItem(String productId, String productName, int quantity, int reorderThreshold) {
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.reorderThreshold = reorderThreshold;
    }

    public String getProductId() { return productId; }
    public String getProductName() { return productName; }
    public int getQuantity() { return quantity; }
    public int getReorderThreshold() { return reorderThreshold; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public boolean isBelowReorderThreshold() {
        return quantity <= reorderThreshold;
    }
}
