package com.social_navigator_ar.demo.repository;

import com.social_navigator_ar.demo.model.ProviderDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProviderDocumentRepository extends JpaRepository<ProviderDocument, Long> {
    List<ProviderDocument> findByProfileIdOrderByUploadedAtDesc(Long profileId);
    long countByProfileId(Long profileId);
}
