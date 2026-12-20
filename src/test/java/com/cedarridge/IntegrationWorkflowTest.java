package com.cedarridge;

import com.cedarridge.claim.repository.ClaimRepository;
import com.cedarridge.contactoutcome.dto.ContactOutcomeRequest;
import com.cedarridge.contactoutcome.repository.ContactOutcomeRepository;
import com.cedarridge.contactoutcome.service.ContactOutcomeService;
import com.cedarridge.ingestion.dto.IngestionResult;
import com.cedarridge.ingestion.repository.IngestionBatchRepository;
import com.cedarridge.ingestion.service.IngestionService;
import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.qualitygap.entity.QualityGap;
import com.cedarridge.qualitygap.repository.QualityGapRepository;
import com.cedarridge.tenant.entity.Tenant;
import com.cedarridge.tenant.repository.TenantRepository;
import com.cedarridge.tenant.security.TenantContext;
import com.cedarridge.worklist.dto.WorklistDtos.WorklistItem;
import com.cedarridge.worklist.service.WorklistService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class IntegrationWorkflowTest {
    private static final UUID SEEDED_TENANT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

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

    @Autowired IngestionService ingestion;
    @Autowired ContactOutcomeService contactOutcomes;
    @Autowired WorklistService worklist;
    @Autowired MemberRepository members;
    @Autowired QualityGapRepository gaps;
    @Autowired ClaimRepository claims;
    @Autowired ContactOutcomeRepository outcomes;
    @Autowired TenantRepository tenants;
    @Autowired IngestionBatchRepository batches;
    private Tenant tenant;

    @BeforeEach
    void setUp() {
        outcomes.deleteAll();
        claims.deleteAll();
        gaps.deleteAll();
        batches.deleteAll();
        members.deleteAll();
        tenant = tenants.findById(SEEDED_TENANT_ID).orElseThrow();
        TenantContext.set(tenant);
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void ingestsMemberIdempotentlyThenClosesOnlyMatchingGapForNewClaim() {
        byte[] memberPage = memberPage();
        IngestionResult first = ingestion.ingestMembers(memberPage);
        IngestionResult repeated = ingestion.ingestMembers(memberPage);

        assertThat(first.processedRecords()).isEqualTo(1);
        assertThat(repeated.duplicateFile()).isTrue();
        assertThat(members.countByTenant_Id(tenant.getId())).isEqualTo(1);
        byte[] refreshedPage = new String(memberPage, StandardCharsets.UTF_8)
            .replace("2026-12-10", "2026-12-11").getBytes(StandardCharsets.UTF_8);
        ingestion.ingestMembers(refreshedPage);
        assertThat(members.countByTenant_Id(tenant.getId())).isEqualTo(1);
        assertThat(gaps.findByTenant_IdAndMember_Id(tenant.getId(), findMember().getId())).hasSize(1);
        assertThat(gaps.findByTenant_IdAndMember_IdAndMeasureCode(
            tenant.getId(), findMember().getId(), "CBP").orElseThrow().getStatus()).isEqualTo("OPEN");

        byte[] claimsFile = """
            {"data":[
              {"mbr_id":"SYN-M-TEST-1","code":"CBP","service_date":"2026-12-12","received_date":"2026-12-14","note":"closes_gap"},
              {"mbr_id":"SYN-M-TEST-1","code":"EED","service_date":"2026-12-12","received_date":"2026-12-14","note":"informational"}
            ]}
            """.getBytes(StandardCharsets.UTF_8);
        IngestionResult claimsResult = ingestion.ingestClaims(claimsFile);
        IngestionResult repeatedClaims = ingestion.ingestClaims(claimsFile);

        assertThat(claimsResult.processedRecords()).isEqualTo(2);
        assertThat(repeatedClaims.duplicateFile()).isTrue();
        assertThat(claims.countByTenant_Id(tenant.getId())).isEqualTo(2);
        byte[] rewrappedClaims = new String(claimsFile, StandardCharsets.UTF_8)
            .replace("\n", " ").getBytes(StandardCharsets.UTF_8);
        ingestion.ingestClaims(rewrappedClaims);
        assertThat(claims.countByTenant_Id(tenant.getId())).isEqualTo(2);
        assertThat(gaps.findByTenant_IdAndMember_IdAndMeasureCode(
            tenant.getId(), findMember().getId(), "CBP").orElseThrow().getStatus()).isEqualTo("CLOSED");
        assertThat(gaps.findByTenant_IdAndMember_IdAndMeasureCode(
            tenant.getId(), findMember().getId(), "EED")).isEmpty();
    }

    @Test
    void rejectsCrossTenantSearchAndEnforcesOutreachPreferences() {
        saveOtherTenantMember();
        assertThat(members.searchByTenantAndFilters(tenant.getId(), null, null, null,
            null, null, null, null, PageRequest.of(0, 10)).getTotalElements()).isZero();

        byte[] memberPage = memberPage();
        ingestion.ingestMembers(memberPage);
        Member member = findMember();
        member.merge(null, null, null, null, null, null, null, null,
            null, null, "active", false, true, false);
        members.save(member);

        var exception = org.junit.jupiter.api.Assertions.assertThrows(
            com.cedarridge.common.exception.ApiException.class,
            () -> contactOutcomes.record(new ContactOutcomeRequest(
                member.getMbrId(), "blocked-channel", "PHONE", "REACHED", OffsetDateTime.now())));
        assertThat(exception.getStatus().value()).isEqualTo(409);
        assertThat(outcomes.count()).isZero();

        ContactOutcomeRequest acceptedOutcome = new ContactOutcomeRequest(
            member.getMbrId(), "allowed-channel", "SMS", "REACHED", OffsetDateTime.now());
        assertThat(contactOutcomes.record(acceptedOutcome)).isEqualTo("ACCEPTED");
        assertThat(contactOutcomes.record(acceptedOutcome)).isEqualTo("DUPLICATE");
        assertThat(outcomes.findByTenant_IdAndIdempotencyKey(
            tenant.getId(), "allowed-channel")).isPresent();
        assertThat(members.findByTenant_IdAndMbrId(tenant.getId(), member.getMbrId())
            .orElseThrow().getLastContactOutcome()).isEqualTo("REACHED");

        Page<WorklistItem> worklistPage = worklist.get(
            null, null, null, null, PageRequest.of(0, 10));
        assertThat(worklistPage.getContent()).hasSize(1);
        assertThat(worklistPage.getContent().get(0).eligibleChannels()).containsExactly("SMS");
    }

    private byte[] memberPage() {
        return """
            {
              "snapshot_date":"2026-12-10",
              "page":1,
              "page_size":50,
              "total_pages":1,
              "next_page":null,
              "data":[{
                "mbr_id":"SYN-M-TEST-1",
                "first_name":"Example",
                "last_name":"Member",
                "risk_level":"High",
                "open_gaps":["CBP"],
                "contact_prefs":{"phone":true,"sms":true,"do_not_contact":false},
                "enrollment_status":"active"
              }]
            }
            """.getBytes(StandardCharsets.UTF_8);
    }

    private Member findMember() {
        return members.findByTenant_IdAndMbrId(tenant.getId(), "SYN-M-TEST-1").orElseThrow();
    }

    private void saveOtherTenantMember() {
        Tenant otherTenant = tenants.save(new Tenant(UUID.randomUUID(), "Other Tenant", "c".repeat(64)));
        Member member = new Member(otherTenant, "SYN-M-TEST-1");
        member.merge("Other", "Tenant", null, null, null, null, null, "High",
            null, null, "active", true, true, false);
        members.save(member);
    }
}
