package com.social_navigator_ar.digest.repository;

import com.social_navigator_ar.digest.domain.EventOrder;
import com.social_navigator_ar.digest.domain.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EventOrderRepository extends JpaRepository<EventOrder, Long> {

    Optional<EventOrder> findByIdempotencyKey(String idempotencyKey);

    /** Просроченные брони для планировщика. */
    List<EventOrder> findByStatusAndExpiresAtBefore(OrderStatus status, LocalDateTime moment);

    List<EventOrder> findByEventIdAndStatus(Long eventId, OrderStatus status);

    List<EventOrder> findByEventId(Long eventId);

    List<EventOrder> findByUserIdOrderByCreatedAtDesc(Long userId);
}
