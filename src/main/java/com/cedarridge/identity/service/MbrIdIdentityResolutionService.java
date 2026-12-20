package com.cedarridge.identity.service;

import com.cedarridge.identity.strategy.IdentityResolutionStrategy;
import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.tenant.entity.Tenant;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Resolves identities deterministically by tenant and vendor mbr_id.
 * Name, phone, sex, and birth year are never used for matching.
 * The supplied dataset has no cross-source alias or global identity key.
 */
@Service
public class MbrIdIdentityResolutionService implements IdentityResolutionStrategy {
    private final MemberRepository members;

    public MbrIdIdentityResolutionService(MemberRepository members) {
        this.members = members;
    }

    @Override
    public Optional<Member> resolve(Tenant tenant, String mbrId) {
        if (!isValidIdentifier(mbrId)) return Optional.empty();
        return members.findByTenant_IdAndMbrId(tenant.getId(), mbrId.trim());
    }

    @Override
    public boolean isValidIdentifier(String mbrId) {
        return mbrId != null && !mbrId.isBlank() && mbrId.equals(mbrId.trim());
    }
}
