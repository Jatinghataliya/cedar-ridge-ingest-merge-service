package com.cedarridge.ingestion.entity;

import com.cedarridge.tenant.entity.Tenant;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "ingestion_batch")
public class IngestionBatch {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "tenant_id") private Tenant tenant;
    @Column(name = "source_type") private String sourceType;
    @Column(name = "file_checksum") private String fileChecksum;
    private String status;
    @Column(name = "total_records") private int totalRecords;
    @Column(name = "processed_records") private int processedRecords;
    @Column(name = "failed_records") private int failedRecords;
    @Column(name = "started_at") private OffsetDateTime startedAt;
    @Column(name = "completed_at") private OffsetDateTime completedAt;
    @Column(name = "error_summary") private String errorSummary;

    protected IngestionBatch() {}
    public IngestionBatch(Tenant tenant, String sourceType, String checksum) {
        this.id = UUID.randomUUID();
        this.tenant = tenant;
        this.sourceType = sourceType;
        this.fileChecksum = checksum;
        this.status = "PROCESSING";
        this.startedAt = OffsetDateTime.now();
    }
    public UUID getId() { return id; }
    public String getStatus() { return status; }
    public int getTotalRecords() { return totalRecords; }
    public int getProcessedRecords() { return processedRecords; }
    public int getFailedRecords() { return failedRecords; }
    public void complete(int total, int processed, int failed, String errorSummary) {
        this.totalRecords = total;
        this.processedRecords = processed;
        this.failedRecords = failed;
        this.status = failed == 0 ? "SUCCESS" : "FAILED";
        this.errorSummary = errorSummary;
        this.completedAt = OffsetDateTime.now();
    }
}
