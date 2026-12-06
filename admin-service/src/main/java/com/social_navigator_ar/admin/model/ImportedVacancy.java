package com.social_navigator_ar.admin.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Найденное парсером объявление/анкета специалиста.
 * Уникальность (source + externalId) — это и есть защита от дублей:
 * записи не удаляются, поэтому то, что парсер уже один раз передал админу
 * (или отсеял), второй раз не появится.
 */
@Entity
@Table(name = "imported_vacancies",
        uniqueConstraints = @UniqueConstraint(columnNames = {"source", "external_id"}))
public class ImportedVacancy {

    public enum Status { NEW, VIEWED, CONTACTED, DISMISSED, AUTO_REJECTED , AWAITING }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String source;                 // PROFI / HH / DEMO

    @Column(name = "external_id", nullable = false, length = 200)
    private String externalId;             // стабильный id источника (url-слаг или id вакансии)

    @Column(length = 300)
    private String title;                  // заголовок / специальность

    @Column(length = 300)
    private String personName;             // имя специалиста или работодателя

    @Column(length = 30)
    private String category;               // psychological / educational / medical / social / legal / commercial

    @Column(length = 200)
    private String city;

    @Column(length = 1500)
    private String snippet;                // сырой текст из источника (кратко)

    @Column(length = 1000)
    private String aiSummary;              // устарело: «кратко от ИИ» больше не заполняется и не показывается

    @Column(name = "ai_tags", length = 400)
    private String aiTags;

    // ---- рабочий кабинет администратора: кто и когда связался с кандидатом ----
    @Column(name = "contacted_by_id")
    private Long contactedById;            // id администратора, который нажал «Написал(а)» (null — никто не брал)

    @Column(name = "contacted_by_name", length = 120)
    private String contactedByName;

    @Column(name = "contacted_at")
    private LocalDateTime contactedAt;

    @Column(name = "answered_at")
    private LocalDateTime answeredAt;      // когда нажали «Ответ получен»                 // короткие метки по резюме от ИИ, через запятую: «дети,РАС,нейропсихология»

    private int relevance;                 // 0..100

    @Column(length = 1000)
    private String sourceUrl;

    @Column(length = 60)
    private String section;                // раздел-источник (logoped, jurist …) — для отладки

    @Column(name = "reject_reason", length = 200)
    private String rejectReason;           // почему карточка отсеяна (для отладки)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.NEW;

    @Column(nullable = false)
    private LocalDateTime foundAt = LocalDateTime.now();

    public Long getId() { return id; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getPersonName() { return personName; }
    public void setPersonName(String personName) { this.personName = personName; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getSnippet() { return snippet; }
    public void setSnippet(String snippet) { this.snippet = snippet; }
    public String getAiSummary() { return aiSummary; }
    public void setAiSummary(String aiSummary) { this.aiSummary = aiSummary; }
    public Long getContactedById() { return contactedById; }
    public void setContactedById(Long contactedById) { this.contactedById = contactedById; }
    public String getContactedByName() { return contactedByName; }
    public void setContactedByName(String contactedByName) { this.contactedByName = contactedByName; }
    public LocalDateTime getContactedAt() { return contactedAt; }
    public void setContactedAt(LocalDateTime contactedAt) { this.contactedAt = contactedAt; }
    public LocalDateTime getAnsweredAt() { return answeredAt; }
    public void setAnsweredAt(LocalDateTime answeredAt) { this.answeredAt = answeredAt; }
    public String getAiTags() { return aiTags; }
    public void setAiTags(String aiTags) { this.aiTags = aiTags; }
    public int getRelevance() { return relevance; }
    public void setRelevance(int relevance) { this.relevance = relevance; }
    public String getSection() { return section; }
    public void setSection(String section) { this.section = section; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public LocalDateTime getFoundAt() { return foundAt; }
    public void setFoundAt(LocalDateTime foundAt) { this.foundAt = foundAt; }
}
