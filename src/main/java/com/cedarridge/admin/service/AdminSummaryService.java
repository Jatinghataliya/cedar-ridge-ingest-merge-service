package com.cedarridge.admin.service;

import com.cedarridge.claim.repository.ClaimRepository;
import com.cedarridge.ingestion.repository.IngestionBatchRepository;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.qualitygap.repository.QualityGapRepository;
import com.cedarridge.tenant.security.TenantContext;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class AdminSummaryService {
    private final IngestionBatchRepository batches;
    private final MemberRepository members;
    private final ClaimRepository claims;
    private final QualityGapRepository gaps;

    public AdminSummaryService(IngestionBatchRepository batches, MemberRepository members,
                               ClaimRepository claims, QualityGapRepository gaps) {
        this.batches = batches;
        this.members = members;
        this.claims = claims;
        this.gaps = gaps;
    }

    public Map<String, Object> summary() {
        var tenant = TenantContext.current();
        UUID id = tenant.getId();
        return Map.of(
            "totalBatches", batches.countByTenant_Id(id),
            "successfulBatches", batches.countByTenant_IdAndStatus(id, "SUCCESS"),
            "failedBatches", batches.countByTenant_IdAndStatus(id, "FAILED"),
            "totalRecordsProcessed", batches.sumProcessedRecordsByTenant(id),
            "totalMembers", members.countByTenant_Id(id),
            "totalClaims", claims.countByTenant_Id(id),
            "openGaps", gaps.countByTenant_IdAndStatus(id, "OPEN"),
            "closedGaps", gaps.countByTenant_IdAndStatus(id, "CLOSED")
        );
    }
}
