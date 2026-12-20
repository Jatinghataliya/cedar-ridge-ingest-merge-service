package com.cedarridge.contactoutcome.entity;

import com.cedarridge.member.entity.Member;
import com.cedarridge.tenant.entity.Tenant;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "contact_outcome")
public class ContactOutcome {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "tenant_id") private Tenant tenant;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "member_id") private Member member;
    @Column(name = "idempotency_key") private String idempotencyKey;
    private String channel;
    private String outcome;
    @Column(name = "occurred_at") private OffsetDateTime occurredAt;
    @Column(name = "created_at") private OffsetDateTime createdAt;

    protected ContactOutcome() {}
    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }
    public ContactOutcome(Tenant tenant, Member member, String idempotencyKey, String channel,
                          String outcome, OffsetDateTime occurredAt) {
        if (!tenant.getId().equals(member.getTenant().getId())) {
            throw new IllegalArgumentException("Tenant and member must belong to the same tenant");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency key is required");
        }
        if (!java.util.Set.of("PHONE", "SMS").contains(channel)) {
            throw new IllegalArgumentException("Invalid contact channel");
        }
        if (!java.util.Set.of("REACHED", "WRONG_NUMBER", "VOICEMAIL", "NO_ANSWER").contains(outcome)) {
            throw new IllegalArgumentException("Invalid contact outcome");
        }
        if (occurredAt == null) throw new IllegalArgumentException("Occurrence time is required");
        this.id = UUID.randomUUID();
        this.tenant = tenant;
        this.member = member;
        this.idempotencyKey = idempotencyKey;
        this.channel = channel;
        this.outcome = outcome;
        this.occurredAt = occurredAt;
        this.createdAt = OffsetDateTime.now();
    }
}
