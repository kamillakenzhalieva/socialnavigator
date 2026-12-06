package com.social_navigator_ar.ai.bot;

import com.social_navigator_ar.ai.session.SharedSession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * API чат-бота. Доступен только вошедшим (зарегистрированным и подтверждённым) пользователям.
 * Вопросы-ответы на странице «Помощь» остаются публичными; чат и «Связаться» требуют входа.
 */
@RestController
@RequestMapping("/api/bot")
public class BotController {

    private final BotService bot;
    private final SharedSession session;

    public BotController(BotService bot, SharedSession session) {
        this.bot = bot;
        this.session = session;
    }

    @PostMapping("/ask")
    public ResponseEntity<Map<String, Object>> ask(@RequestBody Map<String, Object> body,
                                                   @RequestHeader(value = "X-Guest-Key", required = false) String guestKey,
                                                   HttpServletRequest request) {
        BotService.Owner owner = owner(request, guestKey);
        Long conversationId = body.get("conversationId") instanceof Number n ? n.longValue() : null;
        String message = body.get("message") == null ? "" : String.valueOf(body.get("message"));
        BotService.Answer a = bot.ask(owner, conversationId, message);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("conversationId", a.conversationId());
        res.put("title", a.title());
        res.put("answer", a.answer());
        res.put("sources", a.sources().stream().map(s -> {
            Map<String, String> m = new LinkedHashMap<>();
            m.put("title", s.title());
            m.put("type", s.type() == null ? "" : s.type());
            if (s.action() != null) m.put("action", s.action());
            if (s.payload() != null) m.put("payload", s.payload());
            return m;
        }).toList());
        return ResponseEntity.ok(res);
    }

    @GetMapping("/conversations")
    public List<Map<String, Object>> conversations(@RequestHeader(value = "X-Guest-Key", required = false) String guestKey,
                                                   HttpServletRequest request) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (BotConversation c : bot.list(owner(request, guestKey))) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", c.getId());
            row.put("title", c.getTitle());
            row.put("updatedAt", c.getUpdatedAt() == null ? "" : c.getUpdatedAt().toString());
            out.add(row);
        }
        return out;
    }

    @GetMapping("/conversations/{id}")
    public List<Map<String, Object>> messages(@PathVariable Long id,
                                              @RequestHeader(value = "X-Guest-Key", required = false) String guestKey,
                                              HttpServletRequest request) {
        return bot.messagesOf(owner(request, guestKey), id);
    }

    @DeleteMapping("/conversations/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id,
                                                      @RequestHeader(value = "X-Guest-Key", required = false) String guestKey,
                                                      HttpServletRequest request) {
        bot.delete(owner(request, guestKey), id);
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    @ExceptionHandler(BotService.BotException.class)
    public ResponseEntity<Map<String, Object>> onBotError(BotService.BotException e) {
        return ResponseEntity.status(e.getStatus()).body(Map.of("error", e.getMessage()));
    }

    private BotService.Owner owner(HttpServletRequest request, String guestKey) {
        var user = session.currentUser(request);
        if (user.isPresent()) return new BotService.Owner(user.get().id(), null);
        // Чат-бот доступен только зарегистрированным (вошедшим) пользователям
        throw new BotService.BotException(401, "Для общения с чат-ботом нужно войти в аккаунт.");
    }
}
