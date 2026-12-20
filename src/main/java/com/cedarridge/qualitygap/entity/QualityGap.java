package com.cedarridge.qualitygap.entity;

import com.cedarridge.member.entity.Member;
import com.cedarridge.tenant.entity.Tenant;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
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
        this.id = UUID.randomUUID();
        this.tenant = tenant;
        this.member = member;
        this.measureCode = measureCode;
        this.status = status;
        this.createdAt = OffsetDateTime.now();
        this.updatedAt = this.createdAt;
    }
    public UUID getId() { return id; }
    public String getMeasureCode() { return measureCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; this.updatedAt = OffsetDateTime.now(); }
}
