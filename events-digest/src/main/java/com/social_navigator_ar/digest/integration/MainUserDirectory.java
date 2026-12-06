package com.social_navigator_ar.digest.integration;

import java.util.Optional;

/**
 * Read-only доступ к именам пользователей основного сервиса (для списков участников).
 */
public interface MainUserDirectory {

    Optional<String> displayName(Long userId);
}
