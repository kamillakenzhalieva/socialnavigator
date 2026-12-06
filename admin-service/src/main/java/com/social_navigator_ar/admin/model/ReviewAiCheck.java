package com.social_navigator_ar.admin.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Результат проверки отзыва на мат нейросетью (кэш, чтобы не спрашивать ИИ про один и тот же отзыв дважды).
 * words — найденные фрагменты, КАК ОНИ НАПИСАНЫ в тексте (в т.ч. с ошибками, цифрами, латиницей).
 */
@Entity
@Table(name = "review_ai_check")
public class ReviewAiCheck {

    @Id
    @Column(name = "review_id")
    private Long reviewId;

    @Column(nullable = false)
    private boolean flagged;

    @Column(length = 600)
    private String words;

    @Column(name = "checked_at")
    private LocalDateTime checkedAt = LocalDateTime.now();

    public ReviewAiCheck() { }

    public ReviewAiCheck(Long reviewId, boolean flagged, List<String> words) {
        this.reviewId = reviewId;
        this.flagged = flagged;
        this.words = words == null ? "" : String.join("\n", words);
        if (this.words.length() > 590) this.words = this.words.substring(0, 590);
    }

    public Long getReviewId() { return reviewId; }
    public boolean isFlagged() { return flagged; }
    public String getWords() { return words; }
    public LocalDateTime getCheckedAt() { return checkedAt; }

    public List<String> wordList() {
        List<String> out = new ArrayList<>();
        if (words == null) return out;
        Arrays.stream(words.split("\n")).map(String::trim).filter(w -> !w.isEmpty()).forEach(out::add);
        return out;
    }
}
