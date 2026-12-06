package com.social_navigator_ar.admin.repository;

import com.social_navigator_ar.admin.model.ImportRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ImportRunRepository extends JpaRepository<ImportRun, Long> {
    Optional<ImportRun> findFirstByOrderByStartedAtDesc();

    /** Запуски без времени окончания: незавершённые (сервер остановили посреди работы). */
    List<ImportRun> findByFinishedAtIsNull();
}
