package com.social_navigator_ar.demo.repository;

import com.social_navigator_ar.demo.model.ProviderProfile;
import com.social_navigator_ar.demo.model.enums.VerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProviderProfileRepository extends JpaRepository<ProviderProfile, Long> {
    Optional<ProviderProfile> findByUserId(Long userId);
    Optional<ProviderProfile> findByUserEmail(String email);
    Optional<ProviderProfile> findByMarkerId(Long markerId);
    List<ProviderProfile> findByVerificationStatusOrderBySubmittedAtAsc(VerificationStatus status);
    long countByVerificationStatus(VerificationStatus status);
}
