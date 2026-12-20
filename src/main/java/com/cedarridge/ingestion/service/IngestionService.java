package com.cedarridge.ingestion.service;

import com.cedarridge.claim.entity.Claim;
import com.cedarridge.claim.repository.ClaimRepository;
import com.cedarridge.common.exception.ApiException;
import com.cedarridge.ingestion.dto.IngestionResult;
import com.cedarridge.ingestion.entity.IngestionBatch;
import com.cedarridge.ingestion.repository.IngestionBatchRepository;
import com.cedarridge.member.entity.Member;
import com.cedarridge.member.repository.MemberRepository;
import com.cedarridge.identity.strategy.IdentityResolutionStrategy;
import com.cedarridge.merge.service.MemberMergeService;
import com.cedarridge.qualitygap.entity.QualityGap;
import com.cedarridge.qualitygap.repository.QualityGapRepository;
import com.cedarridge.tenant.entity.Tenant;
import com.cedarridge.tenant.security.TenantContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class IngestionService {
    private static final Set<String> RISKS = Set.of("Very High", "High", "Moderate", "Low");
    private static final Set<String> ENROLLMENT = Set.of("active", "pending", "deceased");
    private static final Set<String> MEASURES = Set.of("CBP", "BCS-E", "EED");
    private final ObjectMapper mapper;
    private final MemberRepository members;
    private final QualityGapRepository gaps;
    private final ClaimRepository claims;
    private final IngestionBatchRepository batches;
    private final IdentityResolutionStrategy identityResolution;
    private final MemberMergeService memberMerge;

    public IngestionService(ObjectMapper mapper, MemberRepository members, QualityGapRepository gaps,
                            ClaimRepository claims, IngestionBatchRepository batches,
                            IdentityResolutionStrategy identityResolution,
                            MemberMergeService memberMerge) {
        this.mapper = mapper;
        this.members = members;
        this.gaps = gaps;
        this.claims = claims;
        this.batches = batches;
        this.identityResolution = identityResolution;
        this.memberMerge = memberMerge;
    }

    @Transactional
    public IngestionResult ingestMembers(byte[] content) {
        Tenant tenant = TenantContext.current();
        String checksum = sha256(content);
        Optional<IngestionBatch> existing = batches.findByTenant_IdAndSourceTypeAndFileChecksum(
            tenant.getId(), "MEMBERS", checksum);
        if (existing.isPresent()) {
            IngestionBatch b = existing.get();
            return new IngestionResult(b.getId(), b.getStatus(), b.getTotalRecords(),
                b.getProcessedRecords(), b.getFailedRecords(), true);
        }
        IngestionBatch batch = batches.save(new IngestionBatch(tenant, "MEMBERS", checksum));
        int total = 0, processed = 0, failed = 0;
        StringBuilder errors = new StringBuilder();
        try {
            JsonNode root = mapper.readTree(content);
            JsonNode data = root.path("data");
            if (!data.isArray()) throw new ApiException(HttpStatus.BAD_REQUEST, "Members payload must contain a data array");
            total = data.size();
            for (JsonNode row : data) {
                try {
                    processMember(tenant, row);
                    processed++;
                } catch (Exception ex) {
                    failed++;
                    if (errors.length() < 400) errors.append("Invalid member record; ");
                }
            }
        } catch (ApiException ex) {
            batch.complete(0, 0, 1, ex.getMessage());
            batches.save(batch);
            throw ex;
        } catch (Exception ex) {
            batch.complete(0, 0, 1, "Invalid JSON");
            batches.save(batch);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid JSON");
        }
        batch.complete(total, processed, failed, failed == 0 ? null : errors.toString());
        batches.save(batch);
        return new IngestionResult(batch.getId(), batch.getStatus(), total, processed, failed, false);
    }

    private void processMember(Tenant tenant, JsonNode row) {
        String mbrId = text(row, "mbr_id");
        if (mbrId == null) throw new IllegalArgumentException("Missing mbr_id");
        String risk = text(row, "risk_level");
        String enrollment = text(row, "enrollment_status");
        if (risk != null && !RISKS.contains(risk)) throw new IllegalArgumentException("Invalid risk level");
        if (enrollment != null && !ENROLLMENT.contains(enrollment)) throw new IllegalArgumentException("Invalid enrollment status");

        OffsetDateTime lastContact = null;
        if (row.hasNonNull("last_contact_at")) {
            lastContact = OffsetDateTime.parse(row.path("last_contact_at").asText());
        }
        JsonNode prefs = row.path("contact_prefs");
        Member existing = identityResolution.resolve(tenant, mbrId).orElse(null);
        if (existing == null && !identityResolution.isValidIdentifier(mbrId)) {
            throw new IllegalArgumentException("Invalid member identifier");
        }
        Member member = memberMerge.merge(
            tenant, existing, mbrId,
            text(row, "first_name"), text(row, "last_name"), text(row, "sex"),
            row.has("birth_year") && row.path("birth_year").isInt() ? row.path("birth_year").asInt() : null,
            text(row, "preferred_language"), text(row, "phone"), text(row, "care_manager"), risk,
            lastContact, text(row, "last_contact_outcome"), enrollment,
            prefs.has("phone") ? prefs.path("phone").asBoolean() : null,
            prefs.has("sms") ? prefs.path("sms").asBoolean() : null,
            prefs.has("do_not_contact") ? prefs.path("do_not_contact").asBoolean() : null
        );
        member = members.save(member);

        Set<String> open = new HashSet<>();
        if (row.path("open_gaps").isArray()) {
            for (JsonNode code : row.path("open_gaps")) {
                String measure = code.asText();
                if (MEASURES.contains(measure)) open.add(measure);
            }
        }
        Member persistedMember = member;

        for (QualityGap gap : gaps.findByTenant_IdAndMember_Id(tenant.getId(), persistedMember.getId())) {
            gap.setStatus(open.contains(gap.getMeasureCode()) ? "OPEN" : "CLOSED");
        }
        for (String measure : open) {
            QualityGap gap = gaps.findByTenant_IdAndMember_IdAndMeasureCode(
                tenant.getId(), persistedMember.getId(), measure).orElseGet(
                    () -> new QualityGap(tenant, persistedMember, measure, "OPEN"));
            gap.setStatus("OPEN");
            gaps.save(gap);
        }
    }

    @Transactional
    public IngestionResult ingestClaims(byte[] content) {
        Tenant tenant = TenantContext.current();
        String checksum = sha256(content);
        Optional<IngestionBatch> existing = batches.findByTenant_IdAndSourceTypeAndFileChecksum(
            tenant.getId(), "CLAIMS", checksum);
        if (existing.isPresent()) {
            IngestionBatch b = existing.get();
            return new IngestionResult(b.getId(), b.getStatus(), b.getTotalRecords(),
                b.getProcessedRecords(), b.getFailedRecords(), true);
        }
        IngestionBatch batch = batches.save(new IngestionBatch(tenant, "CLAIMS", checksum));
        int total = 0, processed = 0, failed = 0;
        try {
            JsonNode root = mapper.readTree(content);
            JsonNode data = root.path("data");
            if (!data.isArray()) throw new ApiException(HttpStatus.BAD_REQUEST, "Claims payload must contain a data array");
            total = data.size();
            for (JsonNode row : data) {
                try {
                    processClaim(tenant, row);
                    processed++;
                } catch (Exception ex) {
                    failed++;
                }
            }
        } catch (ApiException ex) {
            batch.complete(0, 0, 1, ex.getMessage());
            batches.save(batch);
            throw ex;
        } catch (Exception ex) {
            batch.complete(0, 0, 1, "Invalid JSON");
            batches.save(batch);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid JSON");
        }
        batch.complete(total, processed, failed, failed == 0 ? null : "Some claim records were invalid");
        batches.save(batch);
        return new IngestionResult(batch.getId(), batch.getStatus(), total, processed, failed, false);
    }

    private void processClaim(Tenant tenant, JsonNode row) {
        String mbrId = text(row, "mbr_id");
        String code = text(row, "code");
        String note = text(row, "note");
        if (mbrId == null || code == null || note == null ||
            !row.has("service_date") || !row.has("received_date")) {
            throw new IllegalArgumentException("Missing claim field");
        }
        LocalDate serviceDate = LocalDate.parse(row.path("service_date").asText());
        LocalDate receivedDate = LocalDate.parse(row.path("received_date").asText());
        String fingerprint = claimFingerprint(mbrId, code, serviceDate, receivedDate, note);
        if (claims.findByTenant_IdAndClaimFingerprint(tenant.getId(), fingerprint).isPresent()) return;
        Member member = members.findByTenant_IdAndMbrId(tenant.getId(), mbrId)
            .orElseThrow(() -> new IllegalArgumentException("Unknown member"));
        claims.save(new Claim(tenant, member, fingerprint, code, serviceDate, receivedDate, note));
        if ("closes_gap".equals(note) && MEASURES.contains(code)) {
            gaps.findByTenant_IdAndMember_IdAndMeasureCode(tenant.getId(), member.getId(), code)
                .ifPresent(gap -> gap.setStatus("CLOSED"));
        }
    }

    public static String claimFingerprint(String mbrId, String code, LocalDate serviceDate,
                                          LocalDate receivedDate, String note) {
        return sha256((mbrId + "|" + code + "|" + serviceDate + "|" + receivedDate + "|" + note).getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256(byte[] content) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(content);
            StringBuilder out = new StringBuilder();
            for (byte b : digest) out.append(String.format(Locale.ROOT, "%02x", b));
            return out.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable");
        }
    }

    private static String text(JsonNode node, String field) {
        if (!node.hasNonNull(field)) return null;
        String value = node.path(field).asText();
        return value == null || value.isBlank() ? null : value;
    }
}
