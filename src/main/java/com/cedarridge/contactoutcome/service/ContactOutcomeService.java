package com.cedarridge.contactoutcome.service;

import com.cedarridge.common.exception.ApiException;
import com.cedarridge.contactoutcome.dto.ContactOutcomeRequest;
import com.cedarridge.contactoutcome.entity.ContactOutcome;
import com.cedarridge.contactoutcome.repository.ContactOutcomeRepository;
import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.tenant.entity.Tenant;
import com.cedarridge.tenant.security.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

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
        var existing = outcomes.findByTenant_IdAndIdempotencyKey(tenant.getId(), request.idempotencyKey());
        if (existing.isPresent()) return "DUPLICATE";
        if (!CHANNELS.contains(request.channel().toUpperCase())) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid channel");
        if (!OUTCOMES.contains(request.outcome().toUpperCase())) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid outcome");
        Member member = members.findByTenant_IdAndMbrId(tenant.getId(), request.mbrId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Member not found"));
        if ("deceased".equalsIgnoreCase(member.getEnrollmentStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Deceased members cannot be contacted");
        }
        if (member.isDoNotContact()) throw new ApiException(HttpStatus.CONFLICT, "Member has do-not-contact preference");
        String channel = request.channel().toUpperCase();
        if ("PHONE".equals(channel) && !member.isPhoneAllowed()) throw new ApiException(HttpStatus.CONFLICT, "Phone contact is not allowed");
        if ("SMS".equals(channel) && !member.isSmsAllowed()) throw new ApiException(HttpStatus.CONFLICT, "SMS contact is not allowed");
        member.updateLatestContact(request.occurredAt(), request.outcome().toUpperCase());
        outcomes.save(new ContactOutcome(tenant, member, request.idempotencyKey(), channel,
            request.outcome().toUpperCase(), request.occurredAt()));
        return "ACCEPTED";
    }
}
