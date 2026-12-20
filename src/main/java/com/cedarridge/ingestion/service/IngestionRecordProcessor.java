package com.cedarridge.ingestion.service;

import com.cedarridge.claim.repository.ClaimRepository;
import com.cedarridge.identity.strategy.IdentityResolutionStrategy;
import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.merge.service.MemberMergeService;
import com.cedarridge.qualitygap.entity.QualityGap;
import com.cedarridge.qualitygap.repository.QualityGapRepository;
import com.cedarridge.tenant.entity.Tenant;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Service
public class IngestionRecordProcessor {
    private static final Set<String> RISKS = Set.of("Very High", "High", "Moderate", "Low");
    private static final Set<String> ENROLLMENT = Set.of("active", "pending", "deceased");
    private static final Set<String> MEASURES = Set.of("CBP", "BCS-E", "EED");
    private final MemberRepository members;
    private final QualityGapRepository gaps;
    private final ClaimRepository claims;
    private final IdentityResolutionStrategy identityResolution;
    private final MemberMergeService memberMerge;
    private final EntityManager entityManager;

    public IngestionRecordProcessor(MemberRepository members, QualityGapRepository gaps,
                                    ClaimRepository claims, IdentityResolutionStrategy identityResolution,
                                    MemberMergeService memberMerge, EntityManager entityManager) {
        this.members = members;
        this.gaps = gaps;
        this.claims = claims;
        this.identityResolution = identityResolution;
        this.memberMerge = memberMerge;
        this.entityManager = entityManager;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void processMember(Tenant tenant, JsonNode row) {
        Tenant lockedTenant = lockTenant(tenant);
        if (row == null || !row.isObject()) throw new IllegalArgumentException("Invalid member record");
        String mbrId = text(row, "mbr_id");
        if (!identityResolution.isValidIdentifier(mbrId)) {
            throw new IllegalArgumentException("Invalid member identifier");
        }
        String risk = text(row, "risk_level");
        String enrollment = text(row, "enrollment_status");
        if (risk == null || !RISKS.contains(risk)) throw new IllegalArgumentException("Invalid risk level");
        if (enrollment == null || !ENROLLMENT.contains(enrollment)) {
            throw new IllegalArgumentException("Invalid enrollment status");
        }
        if (row.hasNonNull("birth_year")
            && (!row.path("birth_year").isIntegralNumber() || !row.path("birth_year").canConvertToInt())) {
            throw new IllegalArgumentException("Invalid birth year");
        }

        OffsetDateTime lastContact = row.hasNonNull("last_contact_at")
            ? OffsetDateTime.parse(row.path("last_contact_at").asText())
            : null;
        JsonNode prefs = row.path("contact_prefs");
        if (!prefs.isObject() || !prefs.path("phone").isBoolean()
            || !prefs.path("sms").isBoolean() || !prefs.path("do_not_contact").isBoolean()) {
            throw new IllegalArgumentException("Invalid communication preferences");
        }
        Boolean phoneAllowed = optionalBoolean(prefs, "phone");
        Boolean smsAllowed = optionalBoolean(prefs, "sms");
        Boolean doNotContact = optionalBoolean(prefs, "do_not_contact");

        Member existing = identityResolution.resolve(lockedTenant, mbrId).orElse(null);
        Member member = memberMerge.merge(
            lockedTenant, existing, mbrId,
            text(row, "first_name"), text(row, "last_name"), text(row, "sex"),
            row.has("birth_year") && row.path("birth_year").isInt() ? row.path("birth_year").asInt() : null,
            text(row, "preferred_language"), text(row, "phone"), text(row, "care_manager"), risk,
            lastContact, text(row, "last_contact_outcome"), enrollment,
            phoneAllowed, smsAllowed, doNotContact
        );

        Set<String> openMeasures = new HashSet<>();
        JsonNode openGaps = row.path("open_gaps");
        if (!openGaps.isArray()) throw new IllegalArgumentException("open_gaps must be an array");
        for (JsonNode code : openGaps) {
            if (!code.isTextual() || !MEASURES.contains(code.asText())) {
                throw new IllegalArgumentException("Unsupported quality measure");
            }
            openMeasures.add(code.asText());
        }
        for (QualityGap gap : gaps.findByTenant_IdAndMember_Id(lockedTenant.getId(), member.getId())) {
            gap.setStatus(openMeasures.contains(gap.getMeasureCode()) ? "OPEN" : "CLOSED");
        }
        for (String measure : openMeasures) {
            QualityGap gap = gaps.findByTenant_IdAndMember_IdAndMeasureCode(
                    lockedTenant.getId(), member.getId(), measure)
                .orElseGet(() -> new QualityGap(lockedTenant, member, measure, "OPEN"));
            gap.setStatus("OPEN");
            gaps.save(gap);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void processClaim(Tenant tenant, JsonNode row) {
        Tenant lockedTenant = lockTenant(tenant);
        if (row == null || !row.isObject()) throw new IllegalArgumentException("Invalid claim record");
        String mbrId = text(row, "mbr_id");
        String code = text(row, "code");
        String note = text(row, "note");
        if (mbrId == null || code == null || note == null
            || !row.hasNonNull("service_date") || !row.hasNonNull("received_date")) {
            throw new IllegalArgumentException("Missing claim field");
        }
        LocalDate serviceDate = LocalDate.parse(row.path("service_date").asText());
        LocalDate receivedDate = LocalDate.parse(row.path("received_date").asText());
        String fingerprint = IngestionService.claimFingerprint(mbrId, code, serviceDate, receivedDate, note);
        Member member = members.findByTenant_IdAndMbrId(lockedTenant.getId(), mbrId)
            .orElseThrow(() -> new IllegalArgumentException("Unknown member"));
        int inserted = claims.insertIfAbsent(UUID.randomUUID(), lockedTenant.getId(), member.getId(),
            fingerprint, code, serviceDate, receivedDate, note);
        if (inserted == 0) return;
        if ("closes_gap".equals(note) && MEASURES.contains(code)) {
            gaps.findByTenant_IdAndMember_IdAndMeasureCode(lockedTenant.getId(), member.getId(), code)
                .ifPresent(gap -> gap.setStatus("CLOSED"));
        }
    }

    private Boolean optionalBoolean(JsonNode object, String field) {
        if (!object.has(field) || object.path(field).isNull()) return null;
        if (!object.path(field).isBoolean()) {
            throw new IllegalArgumentException("Invalid communication preference");
        }
        return object.path(field).asBoolean();
    }

    private String text(JsonNode node, String field) {
        if (!node.hasNonNull(field)) return null;
        String value = node.path(field).asText();
        return value.isBlank() ? null : value;
    }

    private Tenant lockTenant(Tenant tenant) {
        entityManager.createNativeQuery(
                "select pg_advisory_xact_lock(hashtext(cast(?1 as text)), 0)")
            .setParameter(1, tenant.getId().toString())
            .getSingleResult();
        Tenant lockedTenant = entityManager.find(Tenant.class, tenant.getId());
        if (lockedTenant == null) throw new IllegalArgumentException("Tenant no longer exists");
        return lockedTenant;
    }
}
