package com.cedarridge.worklist.service;

import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.qualitygap.entity.QualityGap;
import com.cedarridge.qualitygap.repository.QualityGapRepository;
import com.cedarridge.tenant.security.TenantContext;
import com.cedarridge.worklist.dto.WorklistDtos.WorklistItem;
import com.cedarridge.worklist.strategy.WorklistPriorityStrategy;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class WorklistService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> RISK_LEVELS = Set.of("Very High", "High", "Moderate", "Low");
    private static final Set<String> ENROLLMENT_STATUSES = Set.of("active", "pending", "deceased");
    private static final Set<String> MEASURES = Set.of("CBP", "BCS-E", "EED");
    private final MemberRepository members;
    private final QualityGapRepository gaps;
    private final WorklistPriorityStrategy priorityStrategy;

    public WorklistService(MemberRepository members, QualityGapRepository gaps,
                           WorklistPriorityStrategy priorityStrategy) {
        this.members = members;
        this.gaps = gaps;
        this.priorityStrategy = priorityStrategy;
    }

    public Page<WorklistItem> get(String careManager, String riskLevel, String measureCode,
                                  String enrollmentStatus, Pageable pageable) {
        validate(pageable, riskLevel, measureCode, enrollmentStatus);
        UUID tenantId = TenantContext.current().getId();
        OffsetDateTime now = OffsetDateTime.now();
        Pageable requestedPage = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        Page<Member> candidates = members.findWorklistCandidates(
            tenantId, normalize(careManager), normalize(riskLevel), normalize(enrollmentStatus),
            normalize(measureCode), now.minusDays(priorityStrategy.staleContactDays()),
            priorityStrategy.veryHighRiskWeight(), priorityStrategy.highRiskWeight(),
            priorityStrategy.moderateRiskWeight(), priorityStrategy.lowRiskWeight(),
            priorityStrategy.perOpenGapWeight(), priorityStrategy.noPreviousContactWeight(),
            priorityStrategy.staleContactWeight(), requestedPage);

        List<UUID> memberIds = candidates.getContent().stream().map(Member::getId).toList();
        Map<UUID, List<String>> gapsByMember = memberIds.isEmpty()
            ? Map.of()
            : gaps.findByTenant_IdAndMember_IdInAndStatus(tenantId, memberIds, "OPEN").stream()
                .collect(Collectors.groupingBy(
                    QualityGap::getMemberId,
                    Collectors.mapping(QualityGap::getMeasureCode,
                        Collectors.collectingAndThen(Collectors.toList(), codes -> codes.stream().sorted().toList()))
                ));

        List<WorklistItem> items = candidates.getContent().stream().map(member -> {
            List<String> openGaps = gapsByMember.getOrDefault(member.getId(), List.of());
            WorklistPriorityStrategy.Priority priority = priorityStrategy.calculate(member, openGaps, now);
            List<String> channels = new ArrayList<>(2);
            if (member.isPhoneAllowed()) channels.add("PHONE");
            if (member.isSmsAllowed()) channels.add("SMS");
            return new WorklistItem(member.getMbrId(), member.getCareManager(), member.getRiskLevel(),
                openGaps, priority.score(), priority.explanation(), member.getEnrollmentStatus(), channels);
        }).toList();
        return new PageImpl<>(items, requestedPage, candidates.getTotalElements());
    }

    private void validate(Pageable pageable, String riskLevel, String measureCode, String enrollmentStatus) {
        if (pageable == null || pageable.isUnpaged()) {
            throw new IllegalArgumentException("Pagination is required");
        }
        if (pageable.getPageNumber() < 0 || pageable.getPageSize() < 1
            || pageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page must be zero or greater and size must be between 1 and 100");
        }
        if (riskLevel != null && !riskLevel.isBlank()
            && RISK_LEVELS.stream().noneMatch(value -> value.equalsIgnoreCase(riskLevel.trim()))) {
            throw new IllegalArgumentException("Unsupported risk level");
        }
        if (enrollmentStatus != null && !enrollmentStatus.isBlank()
            && ENROLLMENT_STATUSES.stream().noneMatch(value -> value.equalsIgnoreCase(enrollmentStatus.trim()))) {
            throw new IllegalArgumentException("Unsupported enrollment status");
        }
        if (measureCode != null && !measureCode.isBlank()
            && MEASURES.stream().noneMatch(value -> value.equalsIgnoreCase(measureCode.trim()))) {
            throw new IllegalArgumentException("Unsupported measure code");
        }
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
