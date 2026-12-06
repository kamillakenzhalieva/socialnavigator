package com.social_navigator_ar.admin.repository;

import com.social_navigator_ar.admin.model.Marker; // Используйте вашу сущность Marker
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MarkerRepository extends JpaRepository<Marker, Long> {
}