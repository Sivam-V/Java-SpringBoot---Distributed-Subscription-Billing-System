package com.example.billing.controllers;

import com.example.billing.models.dto.WebhookPayload;
import com.example.billing.services.InvoiceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/webhooks")
@RequiredArgsConstructor
@Slf4j
public class WebhookController {

    private final InvoiceService invoiceService;

    @PostMapping("/payment")
    public ResponseEntity<String> handlePaymentWebhook(@RequestBody WebhookPayload payload) {
        log.info("Received payment webhook for eventId: {}", payload.getEventId());
        
        try {
            invoiceService.processWebhook(payload);
            return ResponseEntity.ok("Webhook processed successfully.");
        } catch (IllegalArgumentException e) {
            log.warn("Invalid webhook payload: {}", e.getMessage());
            return ResponseEntity.badRequest().body("Invalid request: " + e.getMessage());
        } catch (Exception e) {
            log.error("Internal server error while processing webhook", e);
            // Return 500 so the payment gateway retries later
            return ResponseEntity.internalServerError().body("Failed to process webhook.");
        }
    }
}
