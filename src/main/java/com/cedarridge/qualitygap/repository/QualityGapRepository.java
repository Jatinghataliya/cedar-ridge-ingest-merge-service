package com.cedarridge.qualitygap.repository;

import com.cedarridge.qualitygap.entity.QualityGap;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface QualityGapRepository extends JpaRepository<QualityGap, UUID> {
    List<QualityGap> findByTenant_IdAndMember_Id(UUID tenantId, UUID memberId);
    List<QualityGap> findByTenant_IdAndMember_IdInAndStatus(UUID tenantId, Collection<UUID> memberIds, String status);
    Optional<QualityGap> findByTenant_IdAndMember_IdAndMeasureCode(UUID tenantId, UUID memberId, String measureCode);
    long countByTenant_IdAndStatus(UUID tenantId, String status);
}
