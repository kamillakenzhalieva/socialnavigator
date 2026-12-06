package com.social_navigator_ar.admin.repository;

import com.social_navigator_ar.admin.dto.ModerationReviewDTO;
import com.social_navigator_ar.admin.dto.ReviewDTO;
import com.social_navigator_ar.admin.model.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    // Публичная выдача: PUBLISHED + HIDDEN (HIDDEN — это чисто админский флаг «просмотрено», пользователь их видит)
    @Query("SELECT new com.social_navigator_ar.admin.dto.ReviewDTO(r.id, r.text, r.rating, r.createdAt, u.name, m.id) " +
            "FROM Review r " +
            "JOIN r.marker m " +
            "JOIN r.user u " +
            "WHERE m.id = :markerId AND r.status IN (" +
            "  com.social_navigator_ar.admin.model.Review.Status.PUBLISHED, " +
            "  com.social_navigator_ar.admin.model.Review.Status.HIDDEN) " +
            "ORDER BY r.createdAt ASC")
    List<ReviewDTO> findDTOsByMarkerId(@Param("markerId") Long markerId);

    @Query("""
            SELECT new com.social_navigator_ar.admin.dto.ModerationReviewDTO(
                r.id, m.id, m.name, u.name, u.email,
                r.text, '', false,
                r.rating, r.createdAt, CAST(r.status AS string),
                r.removeReason, r.adminComment, r.returnCount,
                r.removedBy, r.removedAt)
            FROM Review r
            JOIN r.marker m
            JOIN r.user u
            ORDER BY r.createdAt DESC
            """)
    List<ModerationReviewDTO> findAllForModerationRaw();

    long countByStatus(Review.Status status);
    void deleteByMarkerId(Long markerId);

    @Query("SELECT r FROM Review r JOIN FETCH r.marker WHERE r.user.id = :userId ORDER BY r.createdAt DESC")
    List<Review> findByUserIdOrderByCreatedAtDesc(@Param("userId") Long userId);

    @Query("SELECT r FROM Review r JOIN FETCH r.marker WHERE r.user.id = :userId AND r.status = :status ORDER BY r.createdAt DESC")
    List<Review> findByUserIdAndStatusOrderByCreatedAtDesc(@Param("userId") Long userId, @Param("status") Review.Status status);

    // Несколько статусов сразу (для «Все»)
    @Query("SELECT r FROM Review r JOIN FETCH r.marker WHERE r.user.id = :userId AND r.status IN :statuses ORDER BY r.createdAt DESC")
    List<Review> findByUserIdAndStatusInOrderByCreatedAtDesc(@Param("userId") Long userId, @Param("statuses") List<Review.Status> statuses);

    long countByUserId(Long userId);
    long countByUserIdAndStatus(Long userId, Review.Status status);
}