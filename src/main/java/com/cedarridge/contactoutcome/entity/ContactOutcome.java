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
    public ContactOutcome(Tenant tenant, Member member, String idempotencyKey, String channel,
                          String outcome, OffsetDateTime occurredAt) {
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
