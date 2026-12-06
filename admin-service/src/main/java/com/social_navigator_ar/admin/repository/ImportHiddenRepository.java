package com.social_navigator_ar.admin.repository;

import com.social_navigator_ar.admin.model.ImportHidden;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ImportHiddenRepository extends JpaRepository<ImportHidden, Long> {
    List<ImportHidden> findByAdminId(Long adminId);
    boolean existsByVacancyIdAndAdminId(Long vacancyId, Long adminId);
}
