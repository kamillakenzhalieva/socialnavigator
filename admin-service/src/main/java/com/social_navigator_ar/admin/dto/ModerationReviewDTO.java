package com.social_navigator_ar.admin.dto;

import java.time.LocalDateTime;

public record ModerationReviewDTO(
        Long id,
        Long markerId,
        String markerName,
        String userName,
        String userEmail,
        String text,
        String censoredText,
        boolean hasProfanity,
        Integer rating,
        LocalDateTime createdAt,
        String status,
        String removeReason,
        String adminComment,
        int returnCount,
        String removedBy,
        LocalDateTime removedAt
) {}