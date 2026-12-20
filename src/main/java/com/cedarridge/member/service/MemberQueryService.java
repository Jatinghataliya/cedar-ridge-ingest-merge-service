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

@Service
public class MemberQueryService {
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
        var tenant = TenantContext.current();
        Page<Member> page = members.findByTenant_Id(tenant.getId(), pageable);
        List<MemberListItem> filtered = page.getContent().stream()
            .filter(m -> mbrId == null || m.getMbrId().contains(mbrId))
            .filter(m -> firstName == null || (m.getFirstName() != null && m.getFirstName().equalsIgnoreCase(firstName)))
            .filter(m -> lastName == null || (m.getLastName() != null && m.getLastName().equalsIgnoreCase(lastName)))
            .filter(m -> riskLevel == null || riskLevel.equalsIgnoreCase(m.getRiskLevel()))
            .filter(m -> enrollmentStatus == null || enrollmentStatus.equalsIgnoreCase(m.getEnrollmentStatus()))
            .filter(m -> careManager == null || careManager.equalsIgnoreCase(m.getCareManager()))
            .filter(m -> measureCode == null || gaps.findByTenant_IdAndMember_IdAndMeasureCode(
                tenant.getId(), m.getId(), measureCode).isPresent())
            .map(m -> new MemberListItem(m.getMbrId(), m.getFirstName(), m.getLastName(),
                m.getRiskLevel(), m.getCareManager(), m.getEnrollmentStatus()))
            .toList();
        return new PageImpl<>(filtered, pageable, filtered.size());
    }
}
