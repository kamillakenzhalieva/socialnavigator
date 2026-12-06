package com.social_navigator_ar.admin.repository;

import com.social_navigator_ar.admin.model.ImportedVacancy;
import com.social_navigator_ar.admin.model.ImportedVacancy.Status;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ImportedVacancyRepository extends JpaRepository<ImportedVacancy, Long> {
    boolean existsBySourceAndExternalId(String source, String externalId);
    List<ImportedVacancy> findByStatusNotInOrderByFoundAtDesc(Collection<Status> statuses);
    long countByStatus(Status status);

    /** Сколько карточек добавлено с указанного момента (начало последнего запуска) и ещё в нужных статусах. */
    long countByFoundAtGreaterThanEqualAndStatusIn(LocalDateTime since, Collection<Status> statuses);

    /** Карточки без меток ИИ (для дозаполнения меток у прежних кандидатов). */
    List<ImportedVacancy> findByStatusNotInAndAiTagsIsNull(Collection<Status> statuses);

    /**
     * Администратор «берёт» кандидата («Написал(а)»). Срабатывает АТОМАРНО и только если никто ещё не взял:
     * если два администратора нажали одновременно, второй получит 0 изменённых строк.
     */
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ImportedVacancy v set v.status = :st, v.contactedById = :adminId, v.contactedByName = :adminName, "
            + "v.contactedAt = :at where v.id = :id and v.contactedById is null and v.status in :allowed")
    int claim(@Param("id") Long id, @Param("adminId") Long adminId, @Param("adminName") String adminName,
              @Param("at") LocalDateTime at, @Param("st") Status st, @Param("allowed") Collection<Status> allowed);
}
