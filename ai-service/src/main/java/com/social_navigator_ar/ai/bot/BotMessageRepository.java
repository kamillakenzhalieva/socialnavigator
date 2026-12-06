package com.social_navigator_ar.ai.bot;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface BotMessageRepository extends JpaRepository<BotMessage, Long> {
    List<BotMessage> findByConversationIdOrderByIdAsc(Long conversationId);
    List<BotMessage> findTop8ByConversationIdOrderByIdDesc(Long conversationId);

    @Transactional
    void deleteByConversationId(Long conversationId);
}
