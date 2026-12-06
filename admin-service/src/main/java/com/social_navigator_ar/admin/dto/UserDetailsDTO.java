package com.social_navigator_ar.admin.dto;

/**
 * DTO для модалки «Подробнее» на странице /admin/users.
 * Содержит только безопасные поля (без password).
 */
public record UserDetailsDTO(
        Long id,
        String name,
        String email,
        String phone,
        String diagnosis,
        Integer childAge
) {}