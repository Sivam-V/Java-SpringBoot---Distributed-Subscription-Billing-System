package com.example.billing.services;

import com.example.billing.models.Invoice;
import com.example.billing.models.InvoiceStatus;
import com.example.billing.models.OutboxEvent;
import com.example.billing.models.Subscription;
import com.example.billing.models.SubscriptionStatus;
import com.example.billing.repositories.InvoiceRepository;
import com.example.billing.repositories.OutboxEventRepository;
import com.example.billing.repositories.SubscriptionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class BillingScheduler {

    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceRepository invoiceRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Scheduled(cron = "0 0 0 * * *", zone = "UTC")
    @Transactional
    public void generateDailyInvoices() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        log.info("Starting daily billing job for date: {}", today);

        List<Subscription> dueSubscriptions = subscriptionRepository
                .findByStatusAndNextBillingDate(SubscriptionStatus.ACTIVE, today);

        log.info("Found {} active subscriptions due for billing today.", dueSubscriptions.size());

        for (Subscription subscription : dueSubscriptions) {
            try {
                createInvoiceForSubscription(subscription, today);
            } catch (Exception e) {
                log.error("Failed to create invoice for subscription ID: {}", subscription.getId(), e);
                // Continue with other subscriptions even if one fails
            }
        }

        log.info("Finished daily billing job.");
    }

    private void createInvoiceForSubscription(Subscription subscription, LocalDate today) {
        // In a real system, we would look up the plan price based on subscription.getPlanId()
        // For this demo, we'll assume a fixed price of 10.00
        BigDecimal amount = new BigDecimal("10.00");

        Invoice invoice = Invoice.builder()
                .subscription(subscription)
                .amount(amount)
                .status(InvoiceStatus.DUE)
                .dueDate(today) // Due immediately
                .createdAt(Instant.now())
                .build();

        invoiceRepository.save(invoice);
        log.debug("Created invoice {} for subscription {}", invoice.getId(), subscription.getId());

        try {
            OutboxEvent event = OutboxEvent.builder()
                    .aggregateType("Invoice")
                    .aggregateId(invoice.getId().toString())
                    .type("InvoiceCreated")
                    .payload(objectMapper.writeValueAsString(invoice))
                    .build();
            outboxEventRepository.save(event);
        } catch (Exception e) {
            log.error("Failed to serialize and save outbox event for invoice {}", invoice.getId(), e);
            throw new RuntimeException("Failed to create outbox event", e);
        }
    }
}
