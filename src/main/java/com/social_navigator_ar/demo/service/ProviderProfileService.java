package com.social_navigator_ar.demo.service;

import com.social_navigator_ar.demo.model.Login;
import com.social_navigator_ar.demo.model.ProviderProfile;
import com.social_navigator_ar.demo.model.enums.AccountType;
import com.social_navigator_ar.demo.model.enums.ProviderType;
import com.social_navigator_ar.demo.model.enums.VerificationStatus;
import com.social_navigator_ar.demo.repository.ProviderProfileRepository;
import com.social_navigator_ar.demo.repository.MarkerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Бизнес-логика профиля поставщика услуг и его верификации.
 */
@Service
public class ProviderProfileService {

    private final ProviderProfileRepository providerProfileRepository;
    private final MarkerRepository markers;

    public ProviderProfileService(ProviderProfileRepository providerProfileRepository, MarkerRepository markers) {
        this.providerProfileRepository = providerProfileRepository;
        this.markers = markers;
    }

    /** Возвращает профиль пользователя или null, если у него нет профиля поставщика. */
    public ProviderProfile findByUser(Login user) {
        return providerProfileRepository.findByUserId(user.getId()).orElse(null);
    }

    /** Создаёт (если нужно) или возвращает профиль поставщика для пользователя. */
    @Transactional
    public ProviderProfile getOrCreate(Login user) {
        return providerProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    ProviderProfile profile = new ProviderProfile();
                    profile.setUser(user);
                    profile.setType(toProviderType(user.getAccountType()));
                    profile.setVerificationStatus(VerificationStatus.PENDING);
                    return providerProfileRepository.save(profile);
                });
    }

    /**
     * Отправляет профиль на проверку. Изменение реквизитов/документов уже вернуло его
     * в PENDING — здесь фиксируем время подачи.
     */
    @Transactional
    public void submitForVerification(ProviderProfile profile) {
        profile.setVerificationStatus(VerificationStatus.PENDING);
        profile.setRejectReason(null);
        profile.setSubmittedAt(LocalDateTime.now());
        profile.setVerifiedAt(null);
        profile.setVerifiedBy(null);
        hideMarker(profile);
        providerProfileRepository.save(profile);
    }

    /** Верифицированный профиль после правки снова уходит на проверку. */
    @Transactional
    public void markPendingAfterEdit(ProviderProfile profile) {
        if (profile.getVerificationStatus() == VerificationStatus.VERIFIED) {
            profile.setVerificationStatus(VerificationStatus.PENDING);
            profile.setVerifiedAt(null);
            profile.setVerifiedBy(null);
            profile.setSubmittedAt(LocalDateTime.now());
            hideMarker(profile);
            providerProfileRepository.save(profile);
        }
    }

    @Transactional
    public void approve(ProviderProfile profile, Login admin) {
        profile.setVerificationStatus(VerificationStatus.VERIFIED);
        profile.setRejectReason(null);
        profile.setVerifiedAt(LocalDateTime.now());
        profile.setVerifiedBy(admin);
        if (profile.getMarker() != null) {
            profile.getMarker().setPublished(true);
            markers.save(profile.getMarker());
        }
        providerProfileRepository.save(profile);
    }

    @Transactional
    public void reject(ProviderProfile profile, Login admin, String reason) {
        if (reason == null || reason.isBlank() || reason.trim().length() > 1000) {
            throw new IllegalArgumentException("Причина обязательна и должна содержать не более 1000 символов");
        }
        if (profile.getMarker() != null) {
            var marker = profile.getMarker();
            marker.setPublished(!marker.isCreatedByProvider());
            markers.save(marker);
            if (!marker.isCreatedByProvider()) profile.setMarker(null);
        }
        profile.setVerificationStatus(VerificationStatus.REJECTED);
        profile.setRejectReason(reason.trim());
        profile.setVerifiedAt(LocalDateTime.now());
        profile.setVerifiedBy(admin);
        providerProfileRepository.save(profile);
    }

    public static ProviderType toProviderType(AccountType accountType) {
        return accountType == AccountType.ORGANIZATION ? ProviderType.ORGANIZATION : ProviderType.SPECIALIST;
    }

    private void hideMarker(ProviderProfile profile) {
        if (profile.getMarker() != null) {
            profile.getMarker().setPublished(false);
            markers.save(profile.getMarker());
        }
    }
}
