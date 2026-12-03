package com.social_navigator_ar.digest.integration;

/**
 * Информация о точке на карте из основного сервиса (read-only снимок).
 */
public record MarkerInfo(
        Long id,
        String name,
        String address,
        Double latitude,
        Double longitude
) {
}
