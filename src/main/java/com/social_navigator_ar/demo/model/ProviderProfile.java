package com.social_navigator_ar.demo.model;

import com.social_navigator_ar.demo.model.enums.ProviderType;
import com.social_navigator_ar.demo.model.enums.VerificationStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

/**
 * Единый профиль поставщика услуг: организации или частного специалиста.
 * Один пользователь (Login) имеет ровно один такой профиль.
 */
@Entity
@Table(name = "provider_profiles")
public class ProviderProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private Login user;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private ProviderType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20,
            columnDefinition = "varchar(20) default 'PENDING'")
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

    @Column(name = "reject_reason", length = 1000)
    private String rejectReason;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @ManyToOne
    @JoinColumn(name = "verified_by")
    private Login verifiedBy;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

<<<<<<< Updated upstream
=======
    /** До какого момента активно платное приоритетное размещение на карте. */
    @Column(name = "priority_until")
    private java.time.Instant priorityUntil;

    public java.time.Instant getPriorityUntil() { return priorityUntil; }
    public void setPriorityUntil(java.time.Instant value) { this.priorityUntil = value; }
    public boolean isPriorityActive() { return isPriorityActiveAt(java.time.Instant.now()); }
    public boolean isPriorityActiveAt(java.time.Instant now) {
        return priorityUntil != null && priorityUntil.isAfter(now)
                && verificationStatus == VerificationStatus.VERIFIED
                && marker != null && marker.isPublished();
    }

>>>>>>> Stashed changes
    // === Общие поля ===
    @Size(max = 255)
    @Column(name = "display_name", length = 255)
    private String displayName;

    @Size(max = 20)
    @Column(name = "contact_phone", length = 20)
    private String contactPhone;

    @Email
    @Size(max = 100)
    @Column(name = "contact_email", length = 100)
    private String contactEmail;

    @Size(max = 255)
    @Column(name = "website", length = 255)
    private String website;

    @Column(name = "description", length = 2000)
    private String description;

    // === Поля организации ===
    @Size(max = 255)
    @Column(name = "legal_name", length = 255)
    private String legalName;

    @Size(max = 12)
    @Column(name = "inn", length = 12)
    private String inn;

    @Size(max = 15)
    @Column(name = "ogrn", length = 15)
    private String ogrn;

    @Size(max = 255)
    @Column(name = "legal_address", length = 255)
    private String legalAddress;

    @Size(max = 255)
    @Column(name = "contact_person", length = 255)
    private String contactPerson;

    // === Поля специалиста ===
    @Size(max = 255)
    @Column(name = "full_name", length = 255)
    private String fullName;

    @Size(max = 255)
    @Column(name = "profession", length = 255)
    private String profession;

    @Size(max = 255)
    @Column(name = "specialization", length = 255)
    private String specialization;

    @Column(name = "experience_years")
    private Integer experienceYears;

    @Column(name = "education", length = 2000)
    private String education;

    // === Привязка организации к точке на карте ===
    @OneToOne
    @JoinColumn(name = "marker_id", unique = true)
    private Marker marker;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (verificationStatus == null) {
            verificationStatus = VerificationStatus.PENDING;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // Геттеры и сеттеры
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Login getUser() { return user; }
    public void setUser(Login user) { this.user = user; }
    public ProviderType getType() { return type; }
    public void setType(ProviderType type) { this.type = type; }
    public VerificationStatus getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(VerificationStatus verificationStatus) { this.verificationStatus = verificationStatus; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
    public Login getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(Login verifiedBy) { this.verifiedBy = verifiedBy; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLegalName() { return legalName; }
    public void setLegalName(String legalName) { this.legalName = legalName; }
    public String getInn() { return inn; }
    public void setInn(String inn) { this.inn = inn; }
    public String getOgrn() { return ogrn; }
    public void setOgrn(String ogrn) { this.ogrn = ogrn; }
    public String getLegalAddress() { return legalAddress; }
    public void setLegalAddress(String legalAddress) { this.legalAddress = legalAddress; }
    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getProfession() { return profession; }
    public void setProfession(String profession) { this.profession = profession; }
    public String getSpecialization() { return specialization; }
    public void setSpecialization(String specialization) { this.specialization = specialization; }
    public Integer getExperienceYears() { return experienceYears; }
    public void setExperienceYears(Integer experienceYears) { this.experienceYears = experienceYears; }
    public String getEducation() { return education; }
    public void setEducation(String education) { this.education = education; }
    public Marker getMarker() { return marker; }
    public void setMarker(Marker marker) { this.marker = marker; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
