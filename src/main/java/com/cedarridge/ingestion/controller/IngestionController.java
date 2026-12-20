package com.cedarridge.ingestion.controller;

import com.cedarridge.ingestion.dto.IngestionResult;
import com.cedarridge.ingestion.service.IngestionService;
import org.springframework.core.io.ClassPathResource;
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

    @PostMapping("/admin/load-fixtures")
    public ResponseEntity<?> loadFixtures() throws IOException {
        int memberBatches = 0;
        for (String name : new String[]{"members_page_1.json", "members_page_2.json", "members_page_3.json"}) {
            byte[] bytes = new ClassPathResource("fixtures/" + name).getContentAsByteArray();
            service.ingestMembers(bytes);
            memberBatches++;
        }
        byte[] claims = new ClassPathResource("fixtures/recent_claims.json").getContentAsByteArray();
        IngestionResult claimsResult = service.ingestClaims(claims);
        return ResponseEntity.ok(java.util.Map.of("memberPagesProcessed", memberBatches, "claims", claimsResult));
    }
}
