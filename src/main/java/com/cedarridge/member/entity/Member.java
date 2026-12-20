package com.cedarridge.member.entity;

import com.cedarridge.tenant.entity.Tenant;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "member")
public class Member {
    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id")
    private Tenant tenant;
    @Column(name = "mbr_id")
    private String mbrId;
    @Column(name = "first_name") private String firstName;
    @Column(name = "last_name") private String lastName;
    private String sex;
    @Column(name = "birth_year") private Integer birthYear;
    @Column(name = "preferred_language") private String preferredLanguage;
    private String phone;
    @Column(name = "care_manager") private String careManager;
    @Column(name = "risk_level") private String riskLevel;
    @Column(name = "last_contact_at") private OffsetDateTime lastContactAt;
    @Column(name = "last_contact_outcome") private String lastContactOutcome;
    @Column(name = "enrollment_status") private String enrollmentStatus;
    @Column(name = "phone_allowed") private boolean phoneAllowed;
    @Column(name = "sms_allowed") private boolean smsAllowed;
    @Column(name = "do_not_contact") private boolean doNotContact;
    @Column(name = "created_at") private OffsetDateTime createdAt;
    @Column(name = "updated_at") private OffsetDateTime updatedAt;
    @Column(name = "source_system") private String sourceSystem;
    @Column(name = "source_updated_at") private OffsetDateTime sourceUpdatedAt;

    protected Member() {}

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public Member(Tenant tenant, String mbrId) {
        if (tenant == null) throw new IllegalArgumentException("Tenant is required");
        if (mbrId == null || mbrId.isBlank() || !mbrId.equals(mbrId.trim())) {
            throw new IllegalArgumentException("A valid member identifier is required");
        }
        this.id = UUID.randomUUID();
        this.tenant = tenant;
        this.mbrId = mbrId;
        this.phoneAllowed = true;
        this.smsAllowed = true;
        this.doNotContact = false;
        this.createdAt = OffsetDateTime.now();
        this.updatedAt = this.createdAt;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public String getMbrId() { return mbrId; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getSex() { return sex; }
    public Integer getBirthYear() { return birthYear; }
    public String getPreferredLanguage() { return preferredLanguage; }
    public String getPhone() { return phone; }
    public String getCareManager() { return careManager; }
    public String getRiskLevel() { return riskLevel; }
    public OffsetDateTime getLastContactAt() { return lastContactAt; }
    public String getLastContactOutcome() { return lastContactOutcome; }
    public String getEnrollmentStatus() { return enrollmentStatus; }
    public String getSourceSystem() { return sourceSystem; }
    public OffsetDateTime getSourceUpdatedAt() { return sourceUpdatedAt; }
    public boolean isPhoneAllowed() { return phoneAllowed; }
    public boolean isSmsAllowed() { return smsAllowed; }
    public boolean isDoNotContact() { return doNotContact; }

    public void merge(String firstName, String lastName, String sex, Integer birthYear,
                      String preferredLanguage, String phone, String careManager, String riskLevel,
                      OffsetDateTime lastContactAt, String lastContactOutcome, String enrollmentStatus,
                      Boolean phoneAllowed, Boolean smsAllowed, Boolean doNotContact) {
        if (riskLevel != null && !Set.of("Very High", "High", "Moderate", "Low").contains(riskLevel)) {
            throw new IllegalArgumentException("Invalid risk level");
        }
        if (enrollmentStatus != null
            && !Set.of("active", "pending", "deceased").contains(enrollmentStatus)) {
            throw new IllegalArgumentException("Invalid enrollment status");
        }
        if (birthYear != null && (birthYear < 1900 || birthYear > 2100)) {
            throw new IllegalArgumentException("Invalid birth year");
        }
        if (firstName != null && !firstName.isBlank()) this.firstName = firstName;
        if (lastName != null && !lastName.isBlank()) this.lastName = lastName;
        if (sex != null && !sex.isBlank()) this.sex = sex;
        if (birthYear != null) this.birthYear = birthYear;
        if (preferredLanguage != null && !preferredLanguage.isBlank()) this.preferredLanguage = preferredLanguage;
        if (phone != null && !phone.isBlank()) this.phone = phone;
        if (careManager != null && !careManager.isBlank()) this.careManager = careManager;
        if (riskLevel != null && !riskLevel.isBlank()) this.riskLevel = riskLevel;
        if (lastContactAt != null && (this.lastContactAt == null || lastContactAt.isAfter(this.lastContactAt))) {
            this.lastContactAt = lastContactAt;
            if (lastContactOutcome != null && !lastContactOutcome.isBlank()) {
                this.lastContactOutcome = lastContactOutcome;
            }
        } else if (lastContactAt == null && this.lastContactAt == null
            && lastContactOutcome != null && !lastContactOutcome.isBlank()) {
            this.lastContactOutcome = lastContactOutcome;
        }
        if (enrollmentStatus != null && !enrollmentStatus.isBlank()) this.enrollmentStatus = enrollmentStatus;
        if (phoneAllowed != null) this.phoneAllowed = phoneAllowed;
        if (smsAllowed != null) this.smsAllowed = smsAllowed;
        if (doNotContact != null) this.doNotContact = doNotContact;
        this.updatedAt = OffsetDateTime.now();
    }

    public void recordSourceUpdate(String sourceSystem, OffsetDateTime sourceUpdatedAt) {
        if (sourceSystem != null && !sourceSystem.isBlank()) this.sourceSystem = sourceSystem;
        if (sourceUpdatedAt != null) this.sourceUpdatedAt = sourceUpdatedAt;
        this.updatedAt = OffsetDateTime.now();
    }

}
