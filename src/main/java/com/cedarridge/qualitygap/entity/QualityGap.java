package com.cedarridge.qualitygap.entity;

import com.cedarridge.member.entity.Member;
import com.cedarridge.tenant.entity.Tenant;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "member_quality_gap")
public class QualityGap {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "tenant_id") private Tenant tenant;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "member_id") private Member member;
    @Column(name = "measure_code") private String measureCode;
    private String status;
    @Column(name = "created_at") private OffsetDateTime createdAt;
    @Column(name = "updated_at") private OffsetDateTime updatedAt;

    protected QualityGap() {}
    public QualityGap(Tenant tenant, Member member, String measureCode, String status) {
        if (!tenant.getId().equals(member.getTenant().getId())) {
            throw new IllegalArgumentException("Tenant and member must belong to the same tenant");
        }
        if (!Set.of("CBP", "BCS-E", "EED").contains(measureCode)) {
            throw new IllegalArgumentException("Unsupported quality measure");
        }
        if (!Set.of("OPEN", "CLOSED").contains(status)) {
            throw new IllegalArgumentException("Invalid gap status");
        }
        this.id = UUID.randomUUID();
        this.tenant = tenant;
        this.member = member;
        this.measureCode = measureCode;
        this.status = status;
        this.createdAt = OffsetDateTime.now();
        this.updatedAt = this.createdAt;
    }
    public UUID getId() { return id; }
    public UUID getMemberId() { return member.getId(); }
    public String getMeasureCode() { return measureCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) {
        if (!Set.of("OPEN", "CLOSED").contains(status)) {
            throw new IllegalArgumentException("Invalid gap status");
        }
        this.status = status;
        this.updatedAt = OffsetDateTime.now();
    }
}
