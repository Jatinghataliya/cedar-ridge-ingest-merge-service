package com.cedarridge.ingestion.dto;

import java.util.UUID;

public record IngestionResult(UUID batchId, String status, int totalRecords, int processedRecords,
                              int failedRecords, boolean duplicateFile) {}
