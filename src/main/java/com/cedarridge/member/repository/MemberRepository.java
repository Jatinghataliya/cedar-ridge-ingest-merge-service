package com.cedarridge.member.repository;

import com.cedarridge.member.entity.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface MemberRepository extends JpaRepository<Member, UUID> {
    Optional<Member> findByTenant_IdAndMbrId(UUID tenantId, String mbrId);
    Page<Member> findByTenant_Id(UUID tenantId, Pageable pageable);
    long countByTenant_Id(UUID tenantId);
}
