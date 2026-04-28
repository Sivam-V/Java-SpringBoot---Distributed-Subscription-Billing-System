package com.example.billing.repositories;

import com.example.billing.models.Subscription;
import com.example.billing.models.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {
    List<Subscription> findByStatusAndNextBillingDate(SubscriptionStatus status, LocalDate nextBillingDate);
}
