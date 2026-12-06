package com.social_navigator_ar.digest.integration;

/**
 * Пользователь основного сервиса «Социальный навигатор», видимый дайджесту.
 * Собирается из общей таблицы сессий и read-only выборки из users / provider_profiles.
 *
 * @param userId         users.id
 * @param email          users.email
 * @param name           users.name
 * @param admin          users.is_admin
 * @param accountType    users.account_type (PARENT / ORGANIZATION / SPECIALIST)
 * @param providerId     provider_profiles.id (может быть null)
 * @param providerType   provider_profiles.type (ORGANIZATION / SPECIALIST, может быть null)
 * @param verified       provider_profiles.verification_status == VERIFIED
 * @param displayName    provider_profiles.display_name или users.name
 * @param markerId       provider_profiles.marker_id (может быть null)
 */
public record DigestUser(
        Long userId,
        String email,
        String name,
        boolean admin,
        String accountType,
        Long providerId,
        String providerType,
        boolean verified,
        String displayName,
        Long markerId
) {
    /** Обычный пользователь может покупать билеты. */
    public boolean isRegularUser() {
        return accountType == null || "PARENT".equals(accountType);
    }

    /** Админ основного сервиса. */
    public boolean isAdmin() {
        return admin;
    }

    /** Верифицированный поставщик услуг может создавать и вести мероприятия. */
    public boolean isVerifiedProvider() {
        boolean isProvider = "ORGANIZATION".equals(accountType) || "SPECIALIST".equals(accountType);
        return isProvider && verified;
    }

    /** Поставщик (независимо от верификации). */
    public boolean isProvider() {
        return "ORGANIZATION".equals(accountType) || "SPECIALIST".equals(accountType);
    }

    /** Отображаемое имя организатора для карточки события. */
    public String organizerDisplayName() {
        if (displayName != null && !displayName.isBlank()) {
            return displayName;
        }
        if (name != null && !name.isBlank()) {
            return name;
        }
        return email;
    }
}
