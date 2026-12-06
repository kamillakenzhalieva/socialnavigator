package com.social_navigator_ar.demo.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "reviews")
public class Review {

    // Статус отзыва для модерации в admin-service.
    // PUBLISHED — виден всем; HIDDEN — админ отметил «просмотрено» (пользователям по-прежнему виден);
    // REMOVED — удалён модератором; RETURNED — возвращён автору на исправление; PENDING_REVIEW — исправлен, ждёт проверки.
    public enum Status { PUBLISHED, HIDDEN, REMOVED, RETURNED, PENDING_REVIEW }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "marker_id", nullable = false)
    private Marker marker;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Login user;

    @NotBlank(message = "Текст отзыва не может быть пустым")
    @Size(max = 500, message = "Отзыв не может быть длиннее 250 символов")
    @Column(nullable = false, length = 500)
    private String text;

    @NotNull(message = "ценка обязательна")
    @Min(value = 1, message = "Оценка должна быть не менее 1")
    @Max(value = 5, message = "Оценка должна быть не более 5")
    @Column(nullable = false)
    private Integer rating;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) default 'PUBLISHED'")
    private Status status = Status.PUBLISHED;

    @Column(name = "remove_reason", length = 500)
    private String removeReason;

    @Column(name = "removed_by", length = 255)
    private String removedBy;

    @Column(name = "removed_at")
    private LocalDateTime removedAt;

    @Column(name = "admin_comment", length = 500)
    private String adminComment;

    @Column(name = "return_count", nullable = false, columnDefinition = "integer default 0")
    private int returnCount = 0;

    @Column(name = "censored_by", length = 255)
    private String censoredBy;

    @Column(name = "censored_at")
    private LocalDateTime censoredAt;

    // Геттеры и сеттеры
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Marker getMarker() { return marker; }
    public void setMarker(Marker marker) { this.marker = marker; }
    public Login getUser() { return user; }
    public void setUser(Login user) { this.user = user; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getRemoveReason() { return removeReason; }
    public void setRemoveReason(String removeReason) { this.removeReason = removeReason; }
    public String getRemovedBy() { return removedBy; }
    public void setRemovedBy(String removedBy) { this.removedBy = removedBy; }
    public LocalDateTime getRemovedAt() { return removedAt; }
    public void setRemovedAt(LocalDateTime removedAt) { this.removedAt = removedAt; }
    public String getAdminComment() { return adminComment; }
    public void setAdminComment(String adminComment) { this.adminComment = adminComment; }
    public int getReturnCount() { return returnCount; }
    public void setReturnCount(int returnCount) { this.returnCount = returnCount; }
    public String getCensoredBy() { return censoredBy; }
    public void setCensoredBy(String censoredBy) { this.censoredBy = censoredBy; }
    public LocalDateTime getCensoredAt() { return censoredAt; }
    public void setCensoredAt(LocalDateTime censoredAt) { this.censoredAt = censoredAt; }
}