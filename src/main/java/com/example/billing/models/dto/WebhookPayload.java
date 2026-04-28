package com.example.billing.models.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WebhookPayload {
    private String eventId; // For idempotency
    private UUID invoiceId;
    private String transactionId;
    private WebhookEventType eventType;

    public enum WebhookEventType {
        PAYMENT_SUCCESS,
        PAYMENT_FAILED
    }
}
