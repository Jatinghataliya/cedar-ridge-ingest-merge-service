package com.cedarridge.ingestion.controller;

import com.cedarridge.ingestion.dto.IngestionResult;
import com.cedarridge.ingestion.service.IngestionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;

@RestController
@RequestMapping("/api/v1")
public class IngestionController {
    private final IngestionService service;
    public IngestionController(IngestionService service) { this.service = service; }

    @PostMapping("/ingestion/members")
    public ResponseEntity<IngestionResult> members(@RequestParam("file") MultipartFile file) throws IOException {
        return ResponseEntity.ok(service.ingestMembers(file.getBytes()));
    }

    @PostMapping("/ingestion/claims")
    public ResponseEntity<IngestionResult> claims(@RequestParam("file") MultipartFile file) throws IOException {
        return ResponseEntity.ok(service.ingestClaims(file.getBytes()));
    }
}
