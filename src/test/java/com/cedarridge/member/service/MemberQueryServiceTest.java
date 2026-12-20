package com.cedarridge.member.service;

import com.cedarridge.member.dto.MemberDtos.MemberListItem;
import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.qualitygap.repository.QualityGapRepository;
import com.cedarridge.tenant.entity.Tenant;
import com.cedarridge.tenant.security.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MemberQueryServiceTest {
    private final MemberRepository members = mock(MemberRepository.class);
    private final MemberQueryService service = new MemberQueryService(
        members, mock(QualityGapRepository.class));
    private final Tenant tenant = new Tenant(UUID.randomUUID(), "Query Tenant", "e".repeat(64));

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void rejectsPageSizesAboveMaximum() {
        TenantContext.set(tenant);
        assertThrows(IllegalArgumentException.class, () -> service.search(
            null, null, null, null, null, null, null, PageRequest.of(0, 101)));
        verifyNoInteractions(members);
    }

    @Test
    void rejectsSensitiveOrUnknownSortProperties() {
        TenantContext.set(tenant);
        assertThrows(IllegalArgumentException.class, () -> service.search(
            null, null, null, null, null, null, null,
            PageRequest.of(0, 20, Sort.by("phone"))));
        verifyNoInteractions(members);
    }

    @Test
    void listDtoDoesNotExposeMemberNamesOrPhone() {
        assertArrayEquals(new String[]{"mbrId", "riskLevel", "careManager", "enrollmentStatus"},
            java.util.Arrays.stream(MemberListItem.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName).toArray(String[]::new));
    }

    @Test
    void appliesAllFiltersWithTenantScopedPagingAndStableSort() {
        TenantContext.set(tenant);
        Member matching = new Member(tenant, "SYN-M-400");
        matching.merge("Sensitive", "Name", null, null, null, null, "Care Manager A",
            "High", null, null, "active", null, null, null);
        when(members.searchByTenantAndFilters(any(), any(), any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(new PageImpl<>(List.of(matching), PageRequest.of(0, 10), 37));

        var result = service.search(" SYN-M-40 ", "given", "family", "High", "active",
            "Manager A", "EED", PageRequest.of(0, 10, Sort.by(Sort.Order.desc("lastName"))));

        assertEquals(37, result.getTotalElements());
        assertEquals("SYN-M-400", result.getContent().get(0).mbrId());
        assertEquals("High", result.getContent().get(0).riskLevel());
        verify(members).searchByTenantAndFilters(
            eq(tenant.getId()), eq("SYN-M-40"), eq("given"), eq("family"), eq("High"),
            eq("active"), eq("Manager A"), eq("EED"), argThat(pageable ->
                pageable.getPageNumber() == 0
                    && pageable.getPageSize() == 10
                    && pageable.getSort().getOrderFor("lastName").getDirection() == Sort.Direction.DESC
                    && pageable.getSort().getOrderFor("mbrId").getDirection() == Sort.Direction.ASC));
    }
}
