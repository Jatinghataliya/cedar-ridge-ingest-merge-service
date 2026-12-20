package com.cedarridge.contactoutcome.service;

import com.cedarridge.common.exception.ApiException;
import com.cedarridge.contactoutcome.dto.ContactOutcomeRequest;
import com.cedarridge.contactoutcome.repository.ContactOutcomeRepository;
import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.tenant.entity.Tenant;
import com.cedarridge.tenant.security.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.Locale;
import java.util.UUID;

@Service
public class ContactOutcomeService {
    private static final Set<String> CHANNELS = Set.of("PHONE", "SMS");
    private static final Set<String> OUTCOMES = Set.of("REACHED", "WRONG_NUMBER", "VOICEMAIL", "NO_ANSWER");
    private final MemberRepository members;
    private final ContactOutcomeRepository outcomes;

    public ContactOutcomeService(MemberRepository members, ContactOutcomeRepository outcomes) {
        this.members = members;
        this.outcomes = outcomes;
    }

    @Transactional
    public String record(ContactOutcomeRequest request) {
        Tenant tenant = TenantContext.current();
        String channel = request.channel().toUpperCase(Locale.ROOT);
        String outcome = request.outcome().toUpperCase(Locale.ROOT);
        if (!CHANNELS.contains(channel)) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid channel");
        if (!OUTCOMES.contains(outcome)) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid outcome");
        var existing = outcomes.findByTenant_IdAndIdempotencyKey(tenant.getId(), request.idempotencyKey());
        if (existing.isPresent()) return "DUPLICATE";
        Member member = members.findByTenant_IdAndMbrId(tenant.getId(), request.mbrId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Member not found"));
        if ("deceased".equalsIgnoreCase(member.getEnrollmentStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Deceased members cannot be contacted");
        }
        if (member.isDoNotContact()) throw new ApiException(HttpStatus.CONFLICT, "Member has do-not-contact preference");
        if ("PHONE".equals(channel) && !member.isPhoneAllowed()) throw new ApiException(HttpStatus.CONFLICT, "Phone contact is not allowed");
        if ("SMS".equals(channel) && !member.isSmsAllowed()) throw new ApiException(HttpStatus.CONFLICT, "SMS contact is not allowed");
        int inserted = outcomes.insertIfAbsent(UUID.randomUUID(), tenant.getId(), member.getId(),
            request.idempotencyKey(), channel, outcome, request.occurredAt());
        if (inserted == 0) return "DUPLICATE";
        members.updateLatestContactIfNewer(tenant.getId(), member.getId(), request.occurredAt(), outcome);
        return "ACCEPTED";
    }
}
