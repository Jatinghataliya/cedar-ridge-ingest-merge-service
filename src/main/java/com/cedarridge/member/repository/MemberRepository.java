package com.cedarridge.member.repository;

import com.cedarridge.member.entity.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface MemberRepository extends JpaRepository<Member, UUID> {
    Optional<Member> findByTenant_IdAndMbrId(UUID tenantId, String mbrId);

    @Query(
        value = """
            select m from Member m
            where m.tenant.id = :tenantId
              and (cast(:mbrId as string) is null or lower(m.mbrId) like lower(concat('%', cast(:mbrId as string), '%')))
              and (cast(:firstName as string) is null or lower(coalesce(m.firstName, '')) like lower(concat('%', cast(:firstName as string), '%')))
              and (cast(:lastName as string) is null or lower(coalesce(m.lastName, '')) like lower(concat('%', cast(:lastName as string), '%')))
              and (cast(:riskLevel as string) is null or lower(m.riskLevel) = lower(cast(:riskLevel as string)))
              and (cast(:enrollmentStatus as string) is null or lower(m.enrollmentStatus) = lower(cast(:enrollmentStatus as string)))
              and (cast(:careManager as string) is null or lower(coalesce(m.careManager, '')) like lower(concat('%', cast(:careManager as string), '%')))
              and (cast(:measureCode as string) is null or exists (
                  select g.id from QualityGap g
                  where g.tenant.id = :tenantId
                    and g.member.id = m.id
                    and upper(g.measureCode) = upper(cast(:measureCode as string))
                    and g.status = 'OPEN'
              ))
            """,
        countQuery = """
            select count(m) from Member m
            where m.tenant.id = :tenantId
              and (cast(:mbrId as string) is null or lower(m.mbrId) like lower(concat('%', cast(:mbrId as string), '%')))
              and (cast(:firstName as string) is null or lower(coalesce(m.firstName, '')) like lower(concat('%', cast(:firstName as string), '%')))
              and (cast(:lastName as string) is null or lower(coalesce(m.lastName, '')) like lower(concat('%', cast(:lastName as string), '%')))
              and (cast(:riskLevel as string) is null or lower(m.riskLevel) = lower(cast(:riskLevel as string)))
              and (cast(:enrollmentStatus as string) is null or lower(m.enrollmentStatus) = lower(cast(:enrollmentStatus as string)))
              and (cast(:careManager as string) is null or lower(coalesce(m.careManager, '')) like lower(concat('%', cast(:careManager as string), '%')))
              and (cast(:measureCode as string) is null or exists (
                  select g.id from QualityGap g
                  where g.tenant.id = :tenantId
                    and g.member.id = m.id
                    and upper(g.measureCode) = upper(cast(:measureCode as string))
                    and g.status = 'OPEN'
              ))
            """
    )
    Page<Member> searchByTenantAndFilters(
        @Param("tenantId") UUID tenantId,
        @Param("mbrId") String mbrId,
        @Param("firstName") String firstName,
        @Param("lastName") String lastName,
        @Param("riskLevel") String riskLevel,
        @Param("enrollmentStatus") String enrollmentStatus,
        @Param("careManager") String careManager,
        @Param("measureCode") String measureCode,
        Pageable pageable);

    @Modifying
    @Query(value = """
        update member
        set last_contact_at = :occurredAt,
            last_contact_outcome = :outcome,
            updated_at = CURRENT_TIMESTAMP
        where id = :memberId
          and tenant_id = :tenantId
          and (last_contact_at is null or last_contact_at < :occurredAt)
        """, nativeQuery = true)
    int updateLatestContactIfNewer(
        @Param("tenantId") UUID tenantId,
        @Param("memberId") UUID memberId,
        @Param("occurredAt") OffsetDateTime occurredAt,
        @Param("outcome") String outcome);

    @Query(
        value = """
            select m.* from member m
            where m.tenant_id = :tenantId
              and coalesce(m.enrollment_status, '') <> 'deceased'
              and m.do_not_contact = false
              and (cast(:careManager as text) is null or lower(coalesce(m.care_manager, '')) like concat('%', lower(cast(:careManager as text)), '%'))
              and (cast(:riskLevel as text) is null or lower(m.risk_level) = lower(cast(:riskLevel as text)))
              and (cast(:enrollmentStatus as text) is null or lower(m.enrollment_status) = lower(cast(:enrollmentStatus as text)))
              and (cast(:measureCode as text) is null or exists (
                  select 1 from member_quality_gap g
                  where g.tenant_id = m.tenant_id and g.member_id = m.id
                    and upper(g.measure_code) = upper(cast(:measureCode as text)) and g.status = 'OPEN'
              ))
            order by (
                case m.risk_level
                    when 'Very High' then :veryHighRiskWeight
                    when 'High' then :highRiskWeight
                    when 'Moderate' then :moderateRiskWeight
                    when 'Low' then :lowRiskWeight
                    else 0
                end
                + :perOpenGapWeight * (
                    select count(*) from member_quality_gap g
                    where g.tenant_id = m.tenant_id and g.member_id = m.id and g.status = 'OPEN'
                )
                + case
                    when m.last_contact_at is null then :noContactWeight
                    when m.last_contact_at < :staleBefore then :staleContactWeight
                    else 0
                end
            ) desc, m.mbr_id asc
            """,
        countQuery = """
            select count(*) from member m
            where m.tenant_id = :tenantId
              and coalesce(m.enrollment_status, '') <> 'deceased'
              and m.do_not_contact = false
              and (cast(:careManager as text) is null or lower(coalesce(m.care_manager, '')) like concat('%', lower(cast(:careManager as text)), '%'))
              and (cast(:riskLevel as text) is null or lower(m.risk_level) = lower(cast(:riskLevel as text)))
              and (cast(:enrollmentStatus as text) is null or lower(m.enrollment_status) = lower(cast(:enrollmentStatus as text)))
              and (cast(:measureCode as text) is null or exists (
                  select 1 from member_quality_gap g
                  where g.tenant_id = m.tenant_id and g.member_id = m.id
                    and upper(g.measure_code) = upper(cast(:measureCode as text)) and g.status = 'OPEN'
              ))
            """,
        nativeQuery = true
    )
    Page<Member> findWorklistCandidates(
        @Param("tenantId") UUID tenantId,
        @Param("careManager") String careManager,
        @Param("riskLevel") String riskLevel,
        @Param("enrollmentStatus") String enrollmentStatus,
        @Param("measureCode") String measureCode,
        @Param("staleBefore") OffsetDateTime staleBefore,
        @Param("veryHighRiskWeight") int veryHighRiskWeight,
        @Param("highRiskWeight") int highRiskWeight,
        @Param("moderateRiskWeight") int moderateRiskWeight,
        @Param("lowRiskWeight") int lowRiskWeight,
        @Param("perOpenGapWeight") int perOpenGapWeight,
        @Param("noContactWeight") int noContactWeight,
        @Param("staleContactWeight") int staleContactWeight,
        Pageable pageable);

    long countByTenant_Id(UUID tenantId);
}
