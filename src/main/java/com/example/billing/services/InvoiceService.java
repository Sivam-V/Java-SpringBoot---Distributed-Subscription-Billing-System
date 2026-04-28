package com.example.billing.services;

import com.example.billing.models.Invoice;
import com.example.billing.models.InvoiceStatus;
import com.example.billing.models.OutboxEvent;
import com.example.billing.models.dto.WebhookPayload;
import com.example.billing.repositories.InvoiceRepository;
import com.example.billing.repositories.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final SubscriptionService subscriptionService;
    private final StringRedisTemplate redisTemplate;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void processWebhook(WebhookPayload payload) {
        String eventId = payload.getEventId();
        String redisKey = "webhook:idempotency:" + eventId;

        // Idempotency check: 24-hour TTL in Redis
        Boolean isNewEvent = redisTemplate.opsForValue().setIfAbsent(redisKey, "processed", Duration.ofHours(24));
        if (Boolean.FALSE.equals(isNewEvent)) {
            log.info("Webhook event {} already processed. Ignoring.", eventId);
            return;
        }

        log.info("Processing webhook event: {}", eventId);

        Invoice invoice = invoiceRepository.findById(payload.getInvoiceId())
                .orElseThrow(() -> new IllegalArgumentException("Invoice not found: " + payload.getInvoiceId()));

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            log.info("Invoice {} is already paid. Ignoring event.", invoice.getId());
            return;
        }

        try {
            if (payload.getEventType() == WebhookPayload.WebhookEventType.PAYMENT_SUCCESS) {
                invoice.setStatus(InvoiceStatus.PAID);
                invoice.setTransactionId(payload.getTransactionId());
                invoiceRepository.save(invoice);
                log.info("Invoice {} marked as PAID for transaction {}.", invoice.getId(), payload.getTransactionId());
                
                // Save OutboxEvent
                OutboxEvent event = OutboxEvent.builder()
                        .aggregateType("Invoice")
                        .aggregateId(invoice.getId().toString())
                        .type("InvoicePaid")
                        .payload(objectMapper.writeValueAsString(invoice))
                        .build();
                outboxEventRepository.save(event);
            } else if (payload.getEventType() == WebhookPayload.WebhookEventType.PAYMENT_FAILED) {
                invoice.setStatus(InvoiceStatus.FAILED);
                invoice.setTransactionId(payload.getTransactionId());
                invoiceRepository.save(invoice);
                log.info("Invoice {} marked as FAILED.", invoice.getId());
                
                // Transition subscription status on failure
                subscriptionService.handleInvoiceFailure(invoice.getSubscription().getId());
            }
        } catch (Exception e) {
            // Remove from Redis so it can be retried if processing actually failed and rolled back
            redisTemplate.delete(redisKey);
            log.error("Failed to process webhook event: {}. Removed idempotency key.", eventId, e);
            throw new RuntimeException("Failed to process webhook event", e);
        }
    }
}
