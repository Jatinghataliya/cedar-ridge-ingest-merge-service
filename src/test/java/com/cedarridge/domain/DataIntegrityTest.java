package com.cedarridge.domain;

import com.cedarridge.claim.entity.Claim;
import com.cedarridge.ingestion.entity.IngestionBatch;
import com.cedarridge.member.entity.Member;
import com.cedarridge.qualitygap.entity.QualityGap;
import com.cedarridge.tenant.entity.Tenant;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class DataIntegrityTest {
    @Test
    void rejectsBlankMemberIdentifiers() {
        Tenant tenant = new Tenant(UUID.randomUUID(), "Test Tenant", "a".repeat(64));
        assertThrows(IllegalArgumentException.class, () -> new Member(tenant, " "));
    }

    @Test
    void rejectsCrossTenantMemberRelationships() {
        Tenant first = new Tenant(UUID.randomUUID(), "First", "a".repeat(64));
        Tenant second = new Tenant(UUID.randomUUID(), "Second", "b".repeat(64));
        Member member = new Member(first, "SYN-M-1");
        assertThrows(IllegalArgumentException.class,
            () -> new QualityGap(second, member, "CBP", "OPEN"));
        assertThrows(IllegalArgumentException.class,
            () -> new Claim(second, member, "0".repeat(64), "CBP",
                LocalDate.parse("2026-12-12"), LocalDate.parse("2026-12-14"), "closes_gap"));
    }

    @Test
    void rejectsInvalidMemberEnumsAndBirthYear() {
        Member member = new Member(new Tenant(UUID.randomUUID(), "Test", "c".repeat(64)), "SYN-M-2");
        assertThrows(IllegalArgumentException.class,
            () -> member.merge(null, null, null, 1800, null, null, null, null,
                null, null, null, null, null, null));
        assertThrows(IllegalArgumentException.class,
            () -> member.merge(null, null, null, null, null, null, null, "Unknown",
                null, null, null, null, null, null));
    }

    @Test
    void rejectsInvalidBatchCountsAndChecksum() {
        Tenant tenant = new Tenant(UUID.randomUUID(), "Test", "d".repeat(64));
        assertThrows(IllegalArgumentException.class,
            () -> new IngestionBatch(tenant, "MEMBERS", "not-a-checksum"));
        IngestionBatch batch = new IngestionBatch(tenant, "MEMBERS", "a".repeat(64));
        assertThrows(IllegalArgumentException.class,
            () -> batch.complete(10, 8, 3, "invalid"));
    }
}
