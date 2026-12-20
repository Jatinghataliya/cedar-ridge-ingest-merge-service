package com.cedarridge.member.service;

import com.cedarridge.common.exception.ApiException;
import com.cedarridge.member.dto.MemberDtos.*;
import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.qualitygap.repository.QualityGapRepository;
import com.cedarridge.tenant.security.TenantContext;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class MemberQueryService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> SORTABLE_FIELDS = Set.of(
        "mbrId", "firstName", "lastName", "riskLevel", "careManager",
        "enrollmentStatus", "lastContactAt", "createdAt", "updatedAt"
    );
    private static final Set<String> RISK_LEVELS = Set.of("Very High", "High", "Moderate", "Low");
    private static final Set<String> ENROLLMENT_STATUSES = Set.of("active", "pending", "deceased");
    private static final Set<String> MEASURE_CODES = Set.of("CBP", "BCS-E", "EED");
    private final MemberRepository members;
    private final QualityGapRepository gaps;

    public MemberQueryService(MemberRepository members, QualityGapRepository gaps) {
        this.members = members;
        this.gaps = gaps;
    }

    public MemberResponse get(String mbrId) {
        var tenant = TenantContext.current();
        Member member = members.findByTenant_IdAndMbrId(tenant.getId(), mbrId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Member not found"));
        List<GapResponse> gapResponses = gaps.findByTenant_IdAndMember_Id(tenant.getId(), member.getId())
            .stream().map(g -> new GapResponse(g.getMeasureCode(), g.getStatus())).toList();
        return new MemberResponse(member.getMbrId(), member.getFirstName(), member.getLastName(),
            member.getSex(), member.getBirthYear(), member.getPreferredLanguage(), member.getRiskLevel(),
            member.getCareManager(), member.getEnrollmentStatus(),
            new CommunicationPreferences(member.isPhoneAllowed(), member.isSmsAllowed(), member.isDoNotContact()),
            member.getLastContactAt(), member.getLastContactOutcome(), gapResponses);
    }

    public Page<MemberListItem> search(String mbrId, String firstName, String lastName, String riskLevel,
                                       String enrollmentStatus, String careManager, String measureCode,
                                       Pageable pageable) {
        Pageable safePageable = validateAndNormalizePageable(pageable);
        validateFilter(riskLevel, RISK_LEVELS, "risk level");
        validateFilter(enrollmentStatus, ENROLLMENT_STATUSES, "enrollment status");
        validateFilter(measureCode, MEASURE_CODES, "measure code");
        var tenant = TenantContext.current();
        return members.searchByTenantAndFilters(
                tenant.getId(),
                normalize(mbrId),
                normalize(firstName),
                normalize(lastName),
                normalize(riskLevel),
                normalize(enrollmentStatus),
                normalize(careManager),
                normalize(measureCode),
                safePageable)
            .map(member -> new MemberListItem(member.getMbrId(), member.getRiskLevel(),
                member.getCareManager(), member.getEnrollmentStatus()));
    }

    private Pageable validateAndNormalizePageable(Pageable pageable) {
        if (pageable == null || pageable.isUnpaged()) {
            throw new IllegalArgumentException("Pagination is required");
        }
        if (pageable.getPageNumber() < 0) {
            throw new IllegalArgumentException("Page must be zero or greater");
        }
        if (pageable.getPageSize() < 1 || pageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new IllegalArgumentException("Unsupported sort field");
            }
        }
        Sort sort = pageable.getSort().isSorted()
            ? pageable.getSort()
            : Sort.by(Sort.Order.asc("mbrId"));
        if (!sort.stream().anyMatch(order -> "mbrId".equals(order.getProperty()))) {
            sort = sort.and(Sort.by(Sort.Order.asc("mbrId")));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private void validateFilter(String value, Set<String> allowed, String label) {
        if (value == null || value.isBlank()) return;
        if (allowed.stream().noneMatch(candidate -> candidate.equalsIgnoreCase(value.trim()))) {
            throw new IllegalArgumentException("Unsupported " + label);
        }
    }
}
