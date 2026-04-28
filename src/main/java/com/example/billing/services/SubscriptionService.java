package com.example.billing.services;

import com.example.billing.models.Subscription;
import com.example.billing.models.SubscriptionStatus;
import com.example.billing.repositories.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;

    @Transactional
    public void handleInvoiceFailure(UUID subscriptionId) {
        log.info("Handling invoice failure for subscriptionId: {}", subscriptionId);
        
        Subscription subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));

        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            log.warn("Subscription {} is already cancelled.", subscriptionId);
            return;
        }

        int failedCount = subscription.getFailedRetryCount() + 1;
        subscription.setFailedRetryCount(failedCount);

        if (failedCount >= 3) {
            subscription.setStatus(SubscriptionStatus.CANCELLED);
            log.info("Subscription {} cancelled after 3 failed retries.", subscriptionId);
        } else {
            subscription.setStatus(SubscriptionStatus.PAST_DUE);
            log.info("Subscription {} marked as PAST_DUE. Failed attempts: {}", subscriptionId, failedCount);
        }

        subscriptionRepository.save(subscription);
    }
}
