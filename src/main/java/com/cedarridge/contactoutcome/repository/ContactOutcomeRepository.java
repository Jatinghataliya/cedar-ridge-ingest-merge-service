package com.cedarridge.contactoutcome.repository;

import com.cedarridge.contactoutcome.entity.ContactOutcome;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface ContactOutcomeRepository extends JpaRepository<ContactOutcome, UUID> {
    Optional<ContactOutcome> findByTenant_IdAndIdempotencyKey(UUID tenantId, String idempotencyKey);
}
