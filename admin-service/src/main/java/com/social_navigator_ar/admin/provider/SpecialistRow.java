package com.social_navigator_ar.admin.provider;

import java.time.LocalDateTime;

/**
<<<<<<< Updated upstream
 * Строка «Реестра специалистов» — одобренный профиль специалиста (provider_profiles, type = SPECIALIST).
 * Обычный JavaBean (геттеры), а не record: SpEL в Thymeleaf читает свойства через getX().
 */
public class SpecialistRow {
    private final Long id;
=======
 * Строка «Реестра специалистов» — одобренный профиль специалиста.
 */
public class SpecialistRow {
    private final Long id;
    private final Long markerId;
>>>>>>> Stashed changes
    private final String name;
    private final String specialization;
    private final String profession;
    private final String experience;
    private final String phone;
    private final String email;
    private final String website;
    private final String about;
    private final String imageUrl;
    private final String diplomaUrl;
    private final LocalDateTime verifiedAt;
<<<<<<< Updated upstream

    public SpecialistRow(Long id, String name, String specialization, String profession, String experience,
                         String phone, String email, String website, String about, String imageUrl,
                         String diplomaUrl, LocalDateTime verifiedAt) {
        this.id = id; this.name = name; this.specialization = specialization; this.profession = profession;
        this.experience = experience; this.phone = phone; this.email = email; this.website = website;
        this.about = about; this.imageUrl = imageUrl; this.diplomaUrl = diplomaUrl; this.verifiedAt = verifiedAt;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    /** Специализация (колонка «Специализация» и фильтр). */
=======
    private final boolean expertVerified;

    public SpecialistRow(Long id, Long markerId, String name, String specialization, String profession, String experience,
                         String phone, String email, String website, String about, String imageUrl,
                         String diplomaUrl, LocalDateTime verifiedAt, boolean expertVerified) {
        this.id = id; this.markerId = markerId; this.name = name; this.specialization = specialization;
        this.profession = profession; this.experience = experience; this.phone = phone; this.email = email;
        this.website = website; this.about = about; this.imageUrl = imageUrl; this.diplomaUrl = diplomaUrl;
        this.verifiedAt = verifiedAt; this.expertVerified = expertVerified;
    }

    public Long getId() { return id; }
    public Long getMarkerId() { return markerId; }
    public String getName() { return name; }
>>>>>>> Stashed changes
    public String getSpecialization() { return specialization; }
    public String getProfession() { return profession; }
    public String getExperience() { return experience; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getWebsite() { return website; }
    public String getAbout() { return about; }
    public String getImageUrl() { return imageUrl; }
<<<<<<< Updated upstream
    /** Ссылка на скачивание диплома (или другого документа) через API верификации. */
    public String getDiplomaUrl() { return diplomaUrl; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
=======
    public String getDiplomaUrl() { return diplomaUrl; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public boolean isExpertVerified() { return expertVerified; }
>>>>>>> Stashed changes
}
