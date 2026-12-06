package com.social_navigator_ar.admin.repository;

import com.social_navigator_ar.admin.model.AdminNotification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdminNotificationRepository extends JpaRepository<AdminNotification, Long> {
    List<AdminNotification> findTop15ByOrderByCreatedAtDesc();
}
