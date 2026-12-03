package com.social_navigator_ar.digest.repository;

import com.social_navigator_ar.digest.domain.Ticket;
import com.social_navigator_ar.digest.domain.enums.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    Optional<Ticket> findByCode(String code);

    List<Ticket> findByOrderId(Long orderId);

    List<Ticket> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Ticket> findByEventIdOrderByCreatedAtDesc(Long eventId);

    long countByEventIdAndStatus(Long eventId, TicketStatus status);

    List<Ticket> findByEventIdAndStatus(Long eventId, TicketStatus status);
}
