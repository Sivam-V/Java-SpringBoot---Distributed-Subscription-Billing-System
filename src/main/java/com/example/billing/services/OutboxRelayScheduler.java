package com.example.billing.services;

import com.example.billing.models.OutboxEvent;
import com.example.billing.repositories.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxRelayScheduler {

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    
    private static final String TOPIC = "billing-events";

    // Runs every 5 seconds
    @Scheduled(fixedDelay = 5000)
    public void relayEvents() {
        // Fetch up to 100 oldest events
        Page<OutboxEvent> eventsPage = outboxEventRepository.findAll(
                PageRequest.of(0, 100, Sort.by(Sort.Direction.ASC, "createdAt")));

        if (eventsPage.isEmpty()) {
            return;
        }

        log.info("Found {} outbox events to process.", eventsPage.getNumberOfElements());

        for (OutboxEvent event : eventsPage.getContent()) {
            publishEvent(event);
        }
    }

    private void publishEvent(OutboxEvent event) {
        String key = event.getAggregateId();
        String payload = event.getPayload();

        kafkaTemplate.send(TOPIC, key, payload).whenComplete((result, ex) -> {
            if (ex == null) {
                log.debug("Successfully published event {} to Kafka topic {}", event.getId(), TOPIC);
                outboxEventRepository.deleteById(event.getId());
            } else {
                log.error("Failed to publish event {} to Kafka. Will retry.", event.getId(), ex);
            }
        });
    }
}
