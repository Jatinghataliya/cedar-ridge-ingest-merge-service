package com.cedarridge.merge;

import com.cedarridge.identity.service.MbrIdIdentityResolutionService;
import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.merge.strategy.GoldenRecordMergeStrategy;
import com.cedarridge.tenant.entity.Tenant;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MemberMergeTest {
    @Test
    void resolvesOnlyByTenantAndMbrId() {
        MemberRepository members = mock(MemberRepository.class);
        Tenant tenant = new Tenant(UUID.randomUUID(), "Test", "a".repeat(64));
        Member member = new Member(tenant, "SYN-M-100");
        when(members.findByTenant_IdAndMbrId(tenant.getId(), "SYN-M-100"))
            .thenReturn(Optional.of(member));

        MbrIdIdentityResolutionService resolver = new MbrIdIdentityResolutionService(members);

        assertTrue(resolver.resolve(tenant, "SYN-M-100").isPresent());
        assertTrue(resolver.resolve(tenant, " SYN-M-100 ").isEmpty());
        assertTrue(resolver.resolve(tenant, "").isEmpty());
        verify(members).findByTenant_IdAndMbrId(tenant.getId(), "SYN-M-100");
    }

    @Test
    void mergePreservesExistingValuesWhenIncomingValuesAreBlank() {
        MemberRepository members = mock(MemberRepository.class);
        Tenant tenant = new Tenant(UUID.randomUUID(), "Test", "b".repeat(64));
        Member member = new Member(tenant, "SYN-M-200");
        member.merge("Existing", "Member", null, null, null, null, null, "Low",
            null, null, null, null, null, null);
        when(members.save(any(Member.class))).thenAnswer(invocation -> invocation.getArgument(0));
        GoldenRecordMergeStrategy merge = new GoldenRecordMergeStrategy(members);

        Member result = merge.merge(tenant, member, "SYN-M-200",
            " ", null, null, null, null, null, null, null,
            null, null, null, null, null, null);

        assertEquals("Existing", result.getFirstName());
        assertEquals("Member", result.getLastName());
        assertEquals("Low", result.getRiskLevel());
    }

    @Test
    void insertsNewMemberForUnknownMbrId() {
        MemberRepository members = mock(MemberRepository.class);
        when(members.save(any(Member.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Tenant tenant = new Tenant(UUID.randomUUID(), "Test", "c".repeat(64));
        GoldenRecordMergeStrategy merge = new GoldenRecordMergeStrategy(members);

        Member result = merge.merge(tenant, null, "SYN-M-300",
            "Ada", "Lovelace", null, null, null, null, null, "High",
            null, null, "active", true, true, false);

        assertEquals("SYN-M-300", result.getMbrId());
        assertEquals("Ada", result.getFirstName());
        assertEquals("High", result.getRiskLevel());
    }
}
