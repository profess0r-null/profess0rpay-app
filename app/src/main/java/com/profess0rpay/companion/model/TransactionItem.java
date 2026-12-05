package com.profess0rpay.companion.model;

public class TransactionItem {
    private String id;
    private String sender;
    private String message;
    private String reason;
    private String simSlot;
    private String timestamp;
    private String status; // "stored", "used", "error", "pending"

    public TransactionItem() {}

    public TransactionItem(String id, String sender, String message, String reason, String simSlot, String timestamp, String status) {
        this.id = id;
        this.sender = sender;
        this.message = message;
        this.reason = reason;
        this.simSlot = simSlot;
        this.timestamp = timestamp;
        this.status = status;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getSimSlot() { return simSlot; }
    public void setSimSlot(String simSlot) { this.simSlot = simSlot; }

    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
