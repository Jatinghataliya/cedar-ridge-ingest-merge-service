package com.cedarridge.claim.entity;

import com.cedarridge.member.entity.Member;
import com.cedarridge.tenant.entity.Tenant;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "claim")
public class Claim {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "tenant_id") private Tenant tenant;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "member_id") private Member member;
    @Column(name = "claim_fingerprint") private String claimFingerprint;
    private String code;
    @Column(name = "service_date") private LocalDate serviceDate;
    @Column(name = "received_date") private LocalDate receivedDate;
    private String note;
    @Column(name = "created_at") private OffsetDateTime createdAt;

    protected Claim() {}
    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }
    public Claim(Tenant tenant, Member member, String fingerprint, String code, LocalDate serviceDate,
                 LocalDate receivedDate, String note) {
        if (!tenant.getId().equals(member.getTenant().getId())) {
            throw new IllegalArgumentException("Tenant and member must belong to the same tenant");
        }
        if (code == null || code.isBlank()) throw new IllegalArgumentException("Claim code is required");
        if (!Set.of("closes_gap", "informational").contains(note)) {
            throw new IllegalArgumentException("Invalid claim note");
        }
        if (receivedDate.isBefore(serviceDate)) throw new IllegalArgumentException("Invalid claim dates");
        this.id = UUID.randomUUID();
        this.tenant = tenant;
        this.member = member;
        this.claimFingerprint = fingerprint;
        this.code = code;
        this.serviceDate = serviceDate;
        this.receivedDate = receivedDate;
        this.note = note;
        this.createdAt = OffsetDateTime.now();
    }
}
