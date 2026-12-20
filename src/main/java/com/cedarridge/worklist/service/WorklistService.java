package com.cedarridge.worklist.service;

import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.qualitygap.entity.QualityGap;
import com.cedarridge.qualitygap.repository.QualityGapRepository;
import com.cedarridge.tenant.security.TenantContext;
import com.cedarridge.worklist.dto.WorklistDtos.WorklistItem;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class WorklistService {
    private final MemberRepository members;
    private final QualityGapRepository gaps;

    public WorklistService(MemberRepository members, QualityGapRepository gaps) {
        this.members = members;
        this.gaps = gaps;
    }

    public Page<WorklistItem> get(String careManager, String riskLevel, String measureCode,
                                  String enrollmentStatus, Pageable pageable) {
        var tenant = TenantContext.current();
        List<WorklistItem> items = members.findByTenant_Id(tenant.getId(), Pageable.unpaged())
            .getContent().stream()
            .filter(m -> !"deceased".equalsIgnoreCase(m.getEnrollmentStatus()))
            .filter(m -> !m.isDoNotContact())
            .filter(m -> careManager == null || careManager.equalsIgnoreCase(m.getCareManager()))
            .filter(m -> riskLevel == null || riskLevel.equalsIgnoreCase(m.getRiskLevel()))
            .filter(m -> enrollmentStatus == null || enrollmentStatus.equalsIgnoreCase(m.getEnrollmentStatus()))
            .map(m -> buildItem(tenant.getId(), m, measureCode))
            .filter(Objects::nonNull)
            .sorted(Comparator.comparingInt(WorklistItem::priorityScore).reversed()
                .thenComparing(WorklistItem::mbrId))
            .toList();
        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), items.size());
        List<WorklistItem> page = start >= items.size() ? List.of() : items.subList(start, end);
        return new PageImpl<>(page, pageable, items.size());
    }

    private WorklistItem buildItem(UUID tenantId, Member member, String measureCode) {
        List<QualityGap> memberGaps = gaps.findByTenant_IdAndMember_Id(tenantId, member.getId());
        List<String> openGaps = memberGaps.stream()
            .filter(g -> "OPEN".equals(g.getStatus()))
            .map(QualityGap::getMeasureCode).sorted().toList();
        if (measureCode != null && openGaps.stream().noneMatch(measureCode::equalsIgnoreCase)) return null;

        int score = switch (member.getRiskLevel() == null ? "" : member.getRiskLevel()) {
            case "Very High" -> 400;
            case "High" -> 300;
            case "Moderate" -> 200;
            case "Low" -> 100;
            default -> 0;
        };
        score += 25 * openGaps.size();
        boolean noContact = member.getLastContactAt() == null;
        if (noContact) score += 10;
        boolean stale = member.getLastContactAt() != null
            && ChronoUnit.DAYS.between(member.getLastContactAt(), OffsetDateTime.now()) > 30;
        if (stale) score += 5;

        List<String> channels = new ArrayList<>();
        if (member.isPhoneAllowed()) channels.add("PHONE");
        if (member.isSmsAllowed()) channels.add("SMS");
        String explanation = "risk=" + scoreForExplanation(member.getRiskLevel())
            + ", open_gaps=" + openGaps.size() + "x25"
            + (noContact ? ", no_previous_contact=10" : "")
            + (stale ? ", stale_contact=5" : "");
        return new WorklistItem(member.getMbrId(), member.getCareManager(), member.getRiskLevel(),
            openGaps, score, explanation, member.getEnrollmentStatus(), channels);
    }

    private int scoreForExplanation(String risk) {
        return switch (risk == null ? "" : risk) {
            case "Very High" -> 400;
            case "High" -> 300;
            case "Moderate" -> 200;
            case "Low" -> 100;
            default -> 0;
        };
    }
}
