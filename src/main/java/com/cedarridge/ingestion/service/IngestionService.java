package com.cedarridge.ingestion.service;

import com.cedarridge.common.exception.ApiException;
import com.cedarridge.ingestion.dto.IngestionResult;
import com.cedarridge.ingestion.entity.IngestionBatch;
import com.cedarridge.ingestion.repository.IngestionBatchRepository;
import com.cedarridge.tenant.entity.Tenant;
import com.cedarridge.tenant.security.TenantContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.*;

@Service
public class IngestionService {
    private static final Logger LOGGER = LoggerFactory.getLogger(IngestionService.class);
    private final ObjectMapper mapper;
    private final IngestionBatchRepository batches;
    private final IngestionRecordProcessor recordProcessor;

    public IngestionService(ObjectMapper mapper, IngestionBatchRepository batches,
                            IngestionRecordProcessor recordProcessor) {
        this.mapper = mapper;
        this.batches = batches;
        this.recordProcessor = recordProcessor;
    }

    @Transactional
    public IngestionResult ingestMembers(byte[] content) {
        Tenant tenant = TenantContext.current();
        String checksum = sha256(content);
        BatchStart batchStart = beginBatch(tenant, "MEMBERS", checksum);
        if (batchStart.duplicate()) {
            IngestionBatch b = batchStart.batch();
            return new IngestionResult(b.getId(), b.getStatus(), b.getTotalRecords(),
                b.getProcessedRecords(), b.getFailedRecords(), true);
        }
        IngestionBatch batch = batchStart.batch();
        int total = 0, processed = 0, failed = 0;
        StringBuilder errors = new StringBuilder();
        try {
            JsonNode root = mapper.readTree(content);
            JsonNode data = root.path("data");
            if (!data.isArray()) throw new ApiException(HttpStatus.BAD_REQUEST, "Members payload must contain a data array");
            validateMemberSnapshot(root, data);
            total = data.size();
            for (JsonNode row : data) {
                try {
                    recordProcessor.processMember(tenant, row);
                    processed++;
                } catch (Exception ex) {
                    failed++;
                    if (errors.length() < 400) errors.append("Invalid member record; ");
                }
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid JSON");
        }
        batch.complete(total, processed, failed, failed == 0 ? null : errors.toString());
        batches.save(batch);
        logCompletion(batch, "MEMBERS");
        return new IngestionResult(batch.getId(), batch.getStatus(), total, processed, failed, false);
    }

    private void validateMemberSnapshot(JsonNode root, JsonNode data) {
        if (!root.path("snapshot_date").isTextual()
            || !root.path("page").isIntegralNumber()
            || !root.path("page").canConvertToInt()
            || !root.path("page_size").isIntegralNumber()
            || !root.path("page_size").canConvertToInt()
            || !root.path("total_pages").isIntegralNumber()
            || !root.path("total_pages").canConvertToInt()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid member snapshot metadata");
        }
        try {
            java.time.LocalDate.parse(root.path("snapshot_date").asText());
        } catch (java.time.format.DateTimeParseException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid member snapshot date");
        }
        int page = root.path("page").asInt();
        int pageSize = root.path("page_size").asInt();
        int totalPages = root.path("total_pages").asInt();
        if (page < 1 || pageSize < 1 || totalPages < 1 || page > totalPages || data.size() > pageSize) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid member snapshot pagination metadata");
        }
    }

    @Transactional
    public IngestionResult ingestClaims(byte[] content) {
        Tenant tenant = TenantContext.current();
        String checksum = sha256(content);
        BatchStart batchStart = beginBatch(tenant, "CLAIMS", checksum);
        if (batchStart.duplicate()) {
            IngestionBatch b = batchStart.batch();
            return new IngestionResult(b.getId(), b.getStatus(), b.getTotalRecords(),
                b.getProcessedRecords(), b.getFailedRecords(), true);
        }
        IngestionBatch batch = batchStart.batch();
        int total = 0, processed = 0, failed = 0;
        try {
            JsonNode root = mapper.readTree(content);
            JsonNode data = root.path("data");
            if (!data.isArray()) throw new ApiException(HttpStatus.BAD_REQUEST, "Claims payload must contain a data array");
            total = data.size();
            for (JsonNode row : data) {
                try {
                    recordProcessor.processClaim(tenant, row);
                    processed++;
                } catch (Exception ex) {
                    failed++;
                }
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid JSON");
        }
        batch.complete(total, processed, failed, failed == 0 ? null : "Some claim records were invalid");
        batches.save(batch);
        logCompletion(batch, "CLAIMS");
        return new IngestionResult(batch.getId(), batch.getStatus(), total, processed, failed, false);
    }

    public static String claimFingerprint(String mbrId, String code, LocalDate serviceDate,
                                          LocalDate receivedDate, String note) {
        return sha256((mbrId + "|" + code + "|" + serviceDate + "|" + receivedDate + "|" + note).getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256(byte[] content) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(content);
            StringBuilder out = new StringBuilder();
            for (byte b : digest) out.append(String.format(Locale.ROOT, "%02x", b));
            return out.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable");
        }
    }

    private void logCompletion(IngestionBatch batch, String sourceType) {
        LOGGER.atInfo()
            .addKeyValue("batchId", batch.getId())
            .addKeyValue("sourceType", sourceType)
            .addKeyValue("status", batch.getStatus())
            .addKeyValue("totalRecords", batch.getTotalRecords())
            .addKeyValue("processedRecords", batch.getProcessedRecords())
            .addKeyValue("failedRecords", batch.getFailedRecords())
            .log("Ingestion completed");
    }

    private BatchStart beginBatch(Tenant tenant, String sourceType, String checksum) {
        int inserted = batches.insertIfAbsent(UUID.randomUUID(), tenant.getId(), sourceType,
            checksum, java.time.OffsetDateTime.now());
        IngestionBatch batch = batches.findByTenant_IdAndSourceTypeAndFileChecksum(
                tenant.getId(), sourceType, checksum)
            .orElseThrow(() -> new IllegalStateException("Ingestion batch insert was not visible"));
        return new BatchStart(batch, inserted == 0);
    }

    private record BatchStart(IngestionBatch batch, boolean duplicate) {}
}
