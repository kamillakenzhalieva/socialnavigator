package com.social_navigator_ar.digest.repository;

import com.social_navigator_ar.digest.domain.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface EventRepository extends JpaRepository<Event, Long>, JpaSpecificationExecutor<Event> {

    List<Event> findByOrganizerUserIdOrderByStartsAtDesc(Long organizerUserId);
}
