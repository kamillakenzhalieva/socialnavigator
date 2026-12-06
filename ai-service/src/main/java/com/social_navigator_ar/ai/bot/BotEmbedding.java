package com.social_navigator_ar.ai.bot;

import jakarta.persistence.*;

/** Кэш вектора (embedding) фрагмента базы знаний, чтобы не считать его заново при каждом запуске. */
@Entity
@Table(name = "bot_embedding")
public class BotEmbedding {

    @Id
    @Column(name = "chunk_key", length = 120)
    private String key;

    @Column(length = 64)
    private String hash;

    @Column(columnDefinition = "text")
    private String vector;

    public BotEmbedding() { }

    public BotEmbedding(String key, String hash, String vector) {
        this.key = key;
        this.hash = hash;
        this.vector = vector;
    }

    public String getKey() { return key; }
    public String getHash() { return hash; }
    public String getVector() { return vector; }
}
