package com.cedarridge.worklist.strategy;

import com.cedarridge.member.entity.Member;
import com.cedarridge.tenant.entity.Tenant;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorklistPriorityStrategyTest {
    private final WorklistPriorityStrategy strategy =
        new WorklistPriorityStrategy(400, 300, 200, 100, 25, 10, 5, 30);
    private final Tenant tenant = new Tenant(UUID.randomUUID(), "Test", "a".repeat(64));

    @Test
    void scoresRiskGapsAndMissingContactWithExplanation() {
        Member member = member("High", null);

        var priority = strategy.calculate(member, List.of("CBP", "EED"), OffsetDateTime.now());

        assertEquals(360, priority.score());
        assertEquals("risk=300, open_gaps=2x25, no_previous_contact=10", priority.explanation());
    }

    @Test
    void addsStaleContactWeightAfterConfiguredThreshold() {
        Member member = member("Moderate", OffsetDateTime.now().minusDays(31));

        var priority = strategy.calculate(member, List.of(), OffsetDateTime.now());

        assertEquals(205, priority.score());
        assertEquals("risk=200, open_gaps=0x25, stale_contact=5", priority.explanation());
    }

    private Member member(String risk, OffsetDateTime lastContact) {
        Member member = new Member(tenant, "SYN-M-1");
        member.merge(null, null, null, null, null, null, null, risk,
            lastContact, null, "active", true, true, false);
        return member;
    }
}
