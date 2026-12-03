package com.social_navigator_ar.digest.repository;

import com.social_navigator_ar.digest.domain.TicketType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TicketTypeRepository extends JpaRepository<TicketType, Long> {

    List<TicketType> findByEventId(Long eventId);

    /**
     * Атомарно резервирует места: списывает только если хватает свободных мест
     * и продажа открыта. Возвращает количество изменённых строк (0 — мест нет).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE TicketType t
               SET t.sold = t.sold + :qty
             WHERE t.id = :id
               AND t.sold + :qty <= t.capacity
               AND (t.saleStart IS NULL OR t.saleStart <= :now)
               AND (t.saleEnd IS NULL OR t.saleEnd >= :now)
            """)
    int reserve(@Param("id") Long id, @Param("qty") int qty, @Param("now") LocalDateTime now);

    /** Возвращает места в продажу при истечении брони или отмене. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE TicketType t
               SET t.sold = t.sold - :qty
             WHERE t.id = :id
               AND t.sold >= :qty
            """)
    int release(@Param("id") Long id, @Param("qty") int qty);
}
