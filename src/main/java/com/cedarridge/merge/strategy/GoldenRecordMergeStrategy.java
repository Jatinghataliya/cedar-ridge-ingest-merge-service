package com.cedarridge.merge.strategy;

import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.merge.service.MemberMergeService;
import com.cedarridge.tenant.entity.Tenant;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;

@Service
public class GoldenRecordMergeStrategy implements MemberMergeService {
    private final MemberRepository members;

    public GoldenRecordMergeStrategy(MemberRepository members) {
        this.members = members;
    }

    @Override
    public Member merge(Tenant tenant, Member existing, String mbrId,
                        String firstName, String lastName, String sex, Integer birthYear,
                        String preferredLanguage, String phone, String careManager, String riskLevel,
                        OffsetDateTime lastContactAt, String lastContactOutcome, String enrollmentStatus,
                        Boolean phoneAllowed, Boolean smsAllowed, Boolean doNotContact) {
        Member member = existing == null ? insert(tenant, mbrId) : existing;
        if (!tenant.getId().equals(member.getTenant().getId())) {
            throw new IllegalArgumentException("Member belongs to a different tenant");
        }
        member.merge(firstName, lastName, sex, birthYear, preferredLanguage, phone, careManager,
            riskLevel, lastContactAt, lastContactOutcome, enrollmentStatus,
            phoneAllowed, smsAllowed, doNotContact);
        member.recordSourceUpdate("member-snapshot", lastContactAt == null
            ? OffsetDateTime.now() : lastContactAt);
        return members.save(member);
    }
}
