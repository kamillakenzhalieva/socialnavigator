package com.social_navigator_ar.ai.bot;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Сообщение в чате. role: "user" — вопрос, "bot" — ответ. sources — «Название|тип» через перевод строки. */
@Entity
@Table(name = "bot_message", indexes = @Index(name = "idx_bot_msg_conv", columnList = "conversation_id"))
public class BotMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conversation_id", nullable = false)
    private Long conversationId;

    @Column(nullable = false, length = 10)
    private String role;

    @Column(length = 4000)
    private String text;

    @Column(length = 1500)
    private String sources;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getConversationId() { return conversationId; }
    public void setConversationId(Long conversationId) { this.conversationId = conversationId; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public String getSources() { return sources; }
    public void setSources(String sources) { this.sources = sources; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
