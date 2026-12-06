package com.social_navigator_ar.ai.bot;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BotConversationRepository extends JpaRepository<BotConversation, Long> {
    List<BotConversation> findTop30ByUserIdOrderByUpdatedAtDesc(Long userId);
    List<BotConversation> findTop30ByGuestKeyOrderByUpdatedAtDesc(String guestKey);
}
