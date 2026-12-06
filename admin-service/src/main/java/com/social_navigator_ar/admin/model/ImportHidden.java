package com.social_navigator_ar.admin.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * «Скрыто для администратора»: обычный админ скрывает карточку только у себя, остальные её по-прежнему видят.
 * Супер-администратор скрывает для всех — это делается статусом DISMISSED у самой карточки, а не этой таблицей.
 */
@Entity
@Table(name = "import_hidden",
        uniqueConstraints = @UniqueConstraint(columnNames = {"vacancy_id", "admin_id"}))
public class ImportHidden {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vacancy_id", nullable = false)
    private Long vacancyId;

    @Column(name = "admin_id", nullable = false)
    private Long adminId;

    @Column(name = "hidden_at")
    private LocalDateTime hiddenAt = LocalDateTime.now();

    public ImportHidden() { }

    public ImportHidden(Long vacancyId, Long adminId) {
        this.vacancyId = vacancyId;
        this.adminId = adminId;
    }

    public Long getId() { return id; }
    public Long getVacancyId() { return vacancyId; }
    public void setVacancyId(Long vacancyId) { this.vacancyId = vacancyId; }
    public Long getAdminId() { return adminId; }
    public void setAdminId(Long adminId) { this.adminId = adminId; }
    public LocalDateTime getHiddenAt() { return hiddenAt; }
    public void setHiddenAt(LocalDateTime hiddenAt) { this.hiddenAt = hiddenAt; }
}
