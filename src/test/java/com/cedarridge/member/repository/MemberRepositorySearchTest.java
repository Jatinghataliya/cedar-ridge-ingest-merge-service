package com.cedarridge.member.repository;

import com.cedarridge.member.entity.Member;
import com.cedarridge.qualitygap.entity.QualityGap;
import com.cedarridge.qualitygap.repository.QualityGapRepository;
import com.cedarridge.tenant.entity.Tenant;
import com.cedarridge.tenant.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Testcontainers(disabledWithoutDocker = true)
class MemberRepositorySearchTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16")
        .withDatabaseName("cedarridge")
        .withUsername("cedarridge")
        .withPassword("cedarridge");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired MemberRepository members;
    @Autowired QualityGapRepository gaps;
    @Autowired TenantRepository tenants;
    private Tenant tenant;

    @BeforeEach
    void setUp() {
        tenant = tenants.save(new Tenant(UUID.randomUUID(), "Search Tenant", "a".repeat(64)));
        Tenant otherTenant = tenants.save(new Tenant(UUID.randomUUID(), "Other Tenant", "b".repeat(64)));

        Member matching = saveMember("SYN-M-100", "Alexandra", "Johnson", "High", "active", "Care Manager A");
        saveMember("SYN-M-101", "Alex", "Jones", "High", "active", "Care Manager A");
        saveMember("SYN-M-102", "Alex", "Johnson", "Low", "pending", "Care Manager B");
        Member foreignTenantMember = new Member(otherTenant, "SYN-M-100");
        foreignTenantMember.merge("Alexandra", "Johnson", null, null, null, null,
            "Care Manager A", "High", null, null, "active", null, null, null);
        members.save(foreignTenantMember);
        gaps.save(new QualityGap(tenant, matching, "EED", "OPEN"));
    }

    @Test
    void appliesAllSearchFiltersAndQualityMeasureInDatabase() {
        Page<Member> result = members.searchByTenantAndFilters(
            tenant.getId(), "syn-m-10", "alex", "john", "high", "ACTIVE",
            "manager a", "EED", PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(Member::getMbrId).containsExactly("SYN-M-100");
    }

    @Test
    void filtersAreTenantScopedAndSortingAndTotalsSpanPages() {
        Page<Member> firstPage = members.searchByTenantAndFilters(
            tenant.getId(), null, "alex", null, null, null, null, null,
            PageRequest.of(0, 2, Sort.by(Sort.Order.desc("mbrId"))));
        Page<Member> secondPage = members.searchByTenantAndFilters(
            tenant.getId(), null, "alex", null, null, null, null, null,
            PageRequest.of(1, 2, Sort.by(Sort.Order.desc("mbrId"))));

        assertThat(firstPage.getTotalElements()).isEqualTo(3);
        assertThat(firstPage.getContent()).extracting(Member::getMbrId)
            .containsExactly("SYN-M-102", "SYN-M-101");
        assertThat(secondPage.getTotalElements()).isEqualTo(3);
        assertThat(secondPage.getContent()).extracting(Member::getMbrId)
            .containsExactly("SYN-M-100");
    }

    private Member saveMember(String mbrId, String firstName, String lastName, String risk,
                              String enrollment, String careManager) {
        Member member = new Member(tenant, mbrId);
        member.merge(firstName, lastName, null, null, null, null, careManager,
            risk, null, null, enrollment, null, null, null);
        return members.save(member);
    }
}
