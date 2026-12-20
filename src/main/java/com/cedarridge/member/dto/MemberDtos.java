package com.cedarridge.member.dto;

import java.time.OffsetDateTime;
import java.util.List;

public class MemberDtos {
    public record GapResponse(String measureCode, String status) {}
    public record CommunicationPreferences(boolean phone, boolean sms, boolean doNotContact) {}
    public record MemberResponse(String mbrId, String firstName, String lastName, String sex,
                                 Integer birthYear, String preferredLanguage, String riskLevel,
                                 String careManager, String enrollmentStatus, CommunicationPreferences preferences,
                                 OffsetDateTime lastContactAt, String lastContactOutcome, List<GapResponse> gaps) {}
    public record MemberListItem(String mbrId, String firstName, String lastName, String riskLevel,
                                 String careManager, String enrollmentStatus) {}
    private MemberDtos() {}
}
