package com.cedarridge.contactoutcome.repository;

import com.cedarridge.contactoutcome.entity.ContactOutcome;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.UUID;
import java.time.OffsetDateTime;

public interface ContactOutcomeRepository extends JpaRepository<ContactOutcome, UUID> {
    Optional<ContactOutcome> findByTenant_IdAndIdempotencyKey(UUID tenantId, String idempotencyKey);

    @Modifying
    @Query(value = """
        insert into contact_outcome
            (id, tenant_id, member_id, idempotency_key, channel, outcome, occurred_at, created_at)
        values
            (:id, :tenantId, :memberId, :idempotencyKey, :channel, :outcome, :occurredAt, CURRENT_TIMESTAMP)
        on conflict (tenant_id, idempotency_key) do nothing
        """, nativeQuery = true)
    int insertIfAbsent(
        @Param("id") UUID id,
        @Param("tenantId") UUID tenantId,
        @Param("memberId") UUID memberId,
        @Param("idempotencyKey") String idempotencyKey,
        @Param("channel") String channel,
        @Param("outcome") String outcome,
        @Param("occurredAt") OffsetDateTime occurredAt);
}
