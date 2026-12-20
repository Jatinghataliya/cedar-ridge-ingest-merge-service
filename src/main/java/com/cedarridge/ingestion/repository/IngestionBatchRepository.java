package com.cedarridge.ingestion.repository;

import com.cedarridge.ingestion.entity.IngestionBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface IngestionBatchRepository extends JpaRepository<IngestionBatch, UUID> {
    Optional<IngestionBatch> findByTenant_IdAndSourceTypeAndFileChecksum(UUID tenantId, String sourceType, String checksum);

    @Modifying
    @Query(value = """
        insert into ingestion_batch
            (id, tenant_id, source_type, file_checksum, status, total_records,
             processed_records, failed_records, started_at)
        values
            (:id, :tenantId, :sourceType, :checksum, 'PROCESSING', 0, 0, 0, :startedAt)
        on conflict (tenant_id, source_type, file_checksum) do nothing
        """, nativeQuery = true)
    int insertIfAbsent(
        @Param("id") UUID id,
        @Param("tenantId") UUID tenantId,
        @Param("sourceType") String sourceType,
        @Param("checksum") String checksum,
        @Param("startedAt") OffsetDateTime startedAt);

    long countByTenant_Id(UUID tenantId);
    long countByTenant_IdAndStatus(UUID tenantId, String status);
    @Query("select coalesce(sum(b.processedRecords), 0) from IngestionBatch b where b.tenant.id = :tenantId")
    long sumProcessedRecordsByTenant(@Param("tenantId") UUID tenantId);
}
