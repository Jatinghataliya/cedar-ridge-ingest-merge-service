package com.cedarridge.contactoutcome.service;

import com.cedarridge.common.exception.ApiException;
import com.cedarridge.contactoutcome.dto.ContactOutcomeRequest;
import com.cedarridge.contactoutcome.entity.ContactOutcome;
import com.cedarridge.contactoutcome.repository.ContactOutcomeRepository;
import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.tenant.entity.Tenant;
import com.cedarridge.tenant.security.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ContactOutcomeServiceTest {
    private final MemberRepository members = mock(MemberRepository.class);
    private final ContactOutcomeRepository outcomes = mock(ContactOutcomeRepository.class);
    private final ContactOutcomeService service = new ContactOutcomeService(members, outcomes);
    private final Tenant tenant = new Tenant(UUID.randomUUID(), "Test", "a".repeat(64));
    private final Member member = new Member(tenant, "SYN-M-1");

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void persistsOutcomeAndOnlyUpdatesLatestContactAfterInsert() {
        TenantContext.set(tenant);
        when(outcomes.findByTenant_IdAndIdempotencyKey(tenant.getId(), "request-1"))
            .thenReturn(Optional.empty());
        when(members.findByTenant_IdAndMbrId(tenant.getId(), "SYN-M-1"))
            .thenReturn(Optional.of(member));
        when(outcomes.insertIfAbsent(any(), any(), any(), any(), any(), any(), any())).thenReturn(1);
        OffsetDateTime occurredAt = OffsetDateTime.now();

        assertEquals("ACCEPTED", service.record(new ContactOutcomeRequest(
            "SYN-M-1", "request-1", "phone", "reached", occurredAt)));

        verify(outcomes).insertIfAbsent(any(UUID.class), eq(tenant.getId()), eq(member.getId()),
            eq("request-1"), eq("PHONE"), eq("REACHED"), eq(occurredAt));
        verify(members).updateLatestContactIfNewer(tenant.getId(), member.getId(), occurredAt, "REACHED");
    }

    @Test
    void returnsDuplicateForAnExistingTenantScopedKey() {
        TenantContext.set(tenant);
        when(outcomes.findByTenant_IdAndIdempotencyKey(tenant.getId(), "request-1"))
            .thenReturn(Optional.of(mock(ContactOutcome.class)));

        assertEquals("DUPLICATE", service.record(new ContactOutcomeRequest(
            "SYN-M-1", "request-1", "PHONE", "REACHED", OffsetDateTime.now())));
        verifyNoInteractions(members);
        verify(outcomes, never()).insertIfAbsent(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void rejectsOptedOutChannelWithoutPersisting() {
        TenantContext.set(tenant);
        member.merge(null, null, null, null, null, null, null, null,
            null, null, "active", false, true, false);
        when(outcomes.findByTenant_IdAndIdempotencyKey(tenant.getId(), "request-1"))
            .thenReturn(Optional.empty());
        when(members.findByTenant_IdAndMbrId(tenant.getId(), "SYN-M-1"))
            .thenReturn(Optional.of(member));

        assertThrows(ApiException.class, () -> service.record(new ContactOutcomeRequest(
            "SYN-M-1", "request-1", "PHONE", "REACHED", OffsetDateTime.now())));
        verify(outcomes, never()).insertIfAbsent(any(), any(), any(), any(), any(), any(), any());
    }
}
