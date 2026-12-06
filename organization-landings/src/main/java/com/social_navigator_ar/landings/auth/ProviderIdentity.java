package com.social_navigator_ar.landings.auth;

public record ProviderIdentity(
        long userId,
        String email,
        String userName,
        String accountType,
        Long providerId,
        String providerType,
        String verificationStatus,
        String displayName,
        String contactPhone,
        String contactEmail,
        String legalAddress
) {
    public boolean isProvider() {
        return providerId != null
                && ("ORGANIZATION".equals(accountType) || "SPECIALIST".equals(accountType))
                && ("ORGANIZATION".equals(providerType) || "SPECIALIST".equals(providerType));
    }

    public boolean isVerifiedProvider() {
        return isProvider() && "VERIFIED".equals(verificationStatus);
    }
}
