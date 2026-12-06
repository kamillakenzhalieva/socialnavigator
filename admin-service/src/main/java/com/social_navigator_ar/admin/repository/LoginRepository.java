package com.social_navigator_ar.admin.repository;

import com.social_navigator_ar.admin.model.Login;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface LoginRepository extends JpaRepository<Login, Long> {
    Optional<Login> findByEmail(String email);
    boolean existsByEmail(String email);
    List<Login> findByIsAdminTrue();
    long countBySuperAdminTrue();

    /** «Все пользователи»: только подтверждённые обычные пользователи. */
    List<Login> findByIsAdminFalseAndVerifiedTrue();

    /** Ждут подтверждения (самые давние сверху). */
    List<Login> findByIsAdminFalseAndVerifiedFalseOrderByCreatedAtAsc();

    long countByIsAdminFalseAndVerifiedFalseAndVerificationClaimedByIsNull();
    long countByIsAdminFalseAndVerifiedFalseAndVerificationClaimedBy(Long adminId);
    long countByIsAdminFalseAndVerifiedTrue();

    /**
     * Администратор «закрепляет» пользователя (нажал кнопку звонка). Срабатывает АТОМАРНО и только если никто
     * ещё не закрепил: при одновременном нажатии двумя админами второй получит 0 изменённых строк.
     */
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Login u set u.verificationClaimedBy = :adminId, u.verificationClaimedAt = :at "
            + "where u.id = :id and u.verified = false and u.isAdmin = false and u.verificationClaimedBy is null")
    int claimVerification(@Param("id") Long id, @Param("adminId") Long adminId, @Param("at") LocalDateTime at);
}
