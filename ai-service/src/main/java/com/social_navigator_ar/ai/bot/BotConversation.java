package com.social_navigator_ar.ai.bot;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Один чат пользователя с помощником («история чатов»). Принадлежит аккаунту (userId) или гостю (guestKey). */
@Entity
@Table(name = "bot_conversation", indexes = {
        @Index(name = "idx_bot_conv_user", columnList = "user_id"),
        @Index(name = "idx_bot_conv_guest", columnList = "guest_key")})
public class BotConversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "guest_key", length = 64)
    private String guestKey;

    @Column(length = 120)
    private String title;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getGuestKey() { return guestKey; }
    public void setGuestKey(String guestKey) { this.guestKey = guestKey; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
