package com.cedarridge.identity.strategy;

import com.cedarridge.member.entity.Member;
import com.cedarridge.tenant.entity.Tenant;
import java.util.Optional;

public interface IdentityResolutionStrategy {
    Optional<Member> resolve(Tenant tenant, String mbrId);
    boolean isValidIdentifier(String mbrId);
}
