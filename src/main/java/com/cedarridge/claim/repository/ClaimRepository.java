package com.cedarridge.claim.repository;

import com.cedarridge.claim.entity.Claim;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface ClaimRepository extends JpaRepository<Claim, UUID> {
    Optional<Claim> findByTenant_IdAndClaimFingerprint(UUID tenantId, String claimFingerprint);
    @Modifying
    @Query(value = """
        insert into claim
            (id, tenant_id, member_id, claim_fingerprint, code, service_date, received_date, note, created_at)
        values
            (:id, :tenantId, :memberId, :fingerprint, :code, :serviceDate, :receivedDate, :note, CURRENT_TIMESTAMP)
        on conflict (tenant_id, claim_fingerprint) do nothing
        """, nativeQuery = true)
    int insertIfAbsent(
        @Param("id") UUID id,
        @Param("tenantId") UUID tenantId,
        @Param("memberId") UUID memberId,
        @Param("fingerprint") String fingerprint,
        @Param("code") String code,
        @Param("serviceDate") LocalDate serviceDate,
        @Param("receivedDate") LocalDate receivedDate,
        @Param("note") String note);
    long countByTenant_Id(UUID tenantId);
}
