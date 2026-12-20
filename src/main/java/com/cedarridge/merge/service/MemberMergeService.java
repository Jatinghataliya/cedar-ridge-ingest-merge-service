package com.cedarridge.merge.service;

import com.cedarridge.member.entity.Member;
import com.cedarridge.tenant.entity.Tenant;
import java.time.OffsetDateTime;

public interface MemberMergeService {
    Member merge(Tenant tenant, Member existing, String mbrId,
                 String firstName, String lastName, String sex, Integer birthYear,
                 String preferredLanguage, String phone, String careManager, String riskLevel,
                 OffsetDateTime lastContactAt, String lastContactOutcome, String enrollmentStatus,
                 Boolean phoneAllowed, Boolean smsAllowed, Boolean doNotContact);

    default Member insert(Tenant tenant, String mbrId) {
        if (!mbrId.equals(mbrId.trim())) throw new IllegalArgumentException("Invalid member identifier");
        return new Member(tenant, mbrId);
    }
}
