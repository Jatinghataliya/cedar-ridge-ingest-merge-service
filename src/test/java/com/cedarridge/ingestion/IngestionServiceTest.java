package com.cedarridge.ingestion;

import com.cedarridge.ingestion.service.IngestionService;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class IngestionServiceTest {
    @Test
    void claimFingerprintIsDeterministic() {
        String first = IngestionService.claimFingerprint("SYN-M-1", "CBP",
            LocalDate.parse("2026-12-12"), LocalDate.parse("2026-12-14"), "closes_gap");
        String second = IngestionService.claimFingerprint("SYN-M-1", "CBP",
            LocalDate.parse("2026-12-12"), LocalDate.parse("2026-12-14"), "closes_gap");
        assertEquals(first, second);
        assertEquals(64, first.length());
    }

    @Test
    void fileChecksumIsDeterministic() {
        assertEquals(IngestionService.sha256("fixture".getBytes()),
            IngestionService.sha256("fixture".getBytes()));
    }
}
