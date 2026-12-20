package com.cedarridge.ingestion.repository;

import com.cedarridge.ingestion.entity.IngestionBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface IngestionBatchRepository extends JpaRepository<IngestionBatch, UUID> {
    Optional<IngestionBatch> findByTenant_IdAndSourceTypeAndFileChecksum(UUID tenantId, String sourceType, String checksum);
    long countByTenant_Id(UUID tenantId);
    long countByTenant_IdAndStatus(UUID tenantId, String status);
}
