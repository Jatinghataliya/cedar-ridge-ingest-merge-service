package com.cedarridge.claim.repository;

import com.cedarridge.claim.entity.Claim;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface ClaimRepository extends JpaRepository<Claim, UUID> {
    Optional<Claim> findByTenant_IdAndClaimFingerprint(UUID tenantId, String claimFingerprint);
    long countByTenant_Id(UUID tenantId);
}
