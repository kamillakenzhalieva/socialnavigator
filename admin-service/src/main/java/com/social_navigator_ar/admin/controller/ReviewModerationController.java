package com.social_navigator_ar.admin.controller;

import com.social_navigator_ar.admin.dto.ModerationReviewDTO;
import com.social_navigator_ar.admin.model.Login;
import com.social_navigator_ar.admin.model.Review;
import com.social_navigator_ar.admin.model.ReviewAiCheck;
import com.social_navigator_ar.admin.moderation.AiProfanityService;
import com.social_navigator_ar.admin.moderation.ProfanityFilter;
import com.social_navigator_ar.admin.moderation.RemovalReason;
import com.social_navigator_ar.admin.repository.LoginRepository;
import com.social_navigator_ar.admin.repository.ReviewRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin/reviews/moderation")
@PreAuthorize("hasRole('ADMIN')")
public class ReviewModerationController {

    private final ReviewRepository reviewRepository;
    private final LoginRepository loginRepository;
    private final ProfanityFilter profanityFilter;
    private final AiProfanityService aiProfanityService;

    public ReviewModerationController(ReviewRepository reviewRepository,
                                      LoginRepository loginRepository,
                                      ProfanityFilter profanityFilter,
                                      AiProfanityService aiProfanityService) {
        this.aiProfanityService = aiProfanityService;
        this.reviewRepository = reviewRepository;
        this.loginRepository = loginRepository;
        this.profanityFilter = profanityFilter;
    }

    @GetMapping
    public String page(Model model, Authentication authentication) {
        Login admin = loginRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("Администратор не найден"));
        model.addAttribute("adminUser", admin);
        model.addAttribute("isSuperAdmin", admin.isSuperAdmin());
        model.addAttribute("currentAdminId", admin.getId());

        // Передаем счетчики для первичной отрисовки
        model.addAttribute("publishedCount", reviewRepository.countByStatus(Review.Status.PUBLISHED));
        model.addAttribute("hiddenCount", reviewRepository.countByStatus(Review.Status.HIDDEN));
        model.addAttribute("removedCount", reviewRepository.countByStatus(Review.Status.REMOVED));
        model.addAttribute("returnedCount", reviewRepository.countByStatus(Review.Status.RETURNED));
        model.addAttribute("pendingCount", reviewRepository.countByStatus(Review.Status.PENDING_REVIEW));

        model.addAttribute("pendingReviewsCount", reviewRepository.countByStatus(Review.Status.PENDING_REVIEW));
        model.addAttribute("removalReasons", RemovalReason.all());
        return "admin-reviews-moderation";
    }

    @GetMapping("/api/list")
    @ResponseBody
    public ResponseEntity<List<ModerationReviewDTO>> list() {
        var raw = reviewRepository.findAllForModerationRaw();
        // ИИ-проверка мата В ДОПОЛНЕНИЕ к словарю — без ожидания: берём готовые результаты из кэша,
        // непроверенные отзывы проверяются в фоне (заголовок X-AI-Pending говорит странице, что список стоит обновить позже)
        var prepared = aiProfanityService.prepareNonBlocking(raw.stream()
                .map(r -> new AiProfanityService.Item(r.id(), r.text())).toList());
        var aiChecks = prepared.checks();
        List<ModerationReviewDTO> body = raw.stream()
                .map(dto -> new ModerationReviewDTO(
                        dto.id(),
                        dto.markerId(),
                        dto.markerName(),
                        dto.userName(),
                        dto.userEmail(),
                        dto.text() != null ? dto.text() : "",
                        profanityFilter.censor(aiMasked(dto.text(), aiChecks.get(dto.id()))),
                        profanityFilter.hasProfanity(dto.text())
                                || (aiChecks.get(dto.id()) != null && aiChecks.get(dto.id()).isFlagged()),
                        dto.rating(),
                        dto.createdAt(),
                        dto.status(),
                        dto.removeReason(),
                        dto.adminComment(),
                        dto.returnCount(),
                        dto.removedBy(),
                        dto.removedAt()))
                .collect(Collectors.toList());
        return ResponseEntity.ok().header("X-AI-Pending", String.valueOf(prepared.pending())).body(body);
    }

    @GetMapping("/api/counts")
    @ResponseBody
    public Map<String, Long> getCounts() {
        return Map.of(
                "PUBLISHED", reviewRepository.countByStatus(Review.Status.PUBLISHED),
                "HIDDEN", reviewRepository.countByStatus(Review.Status.HIDDEN),
                "RETURNED", reviewRepository.countByStatus(Review.Status.RETURNED),
                "REMOVED", reviewRepository.countByStatus(Review.Status.REMOVED),
                "PENDING_REVIEW", reviewRepository.countByStatus(Review.Status.PENDING_REVIEW)
        );
    }

    @PostMapping("/api/{id}/hide")
    @ResponseBody
    public ResponseEntity<?> hide(@PathVariable Long id, Authentication auth) {
        return reviewRepository.findById(id).map(r -> {
            r.setStatus(Review.Status.HIDDEN);
            r.setRemovedBy(adminName(auth));
            reviewRepository.save(r);
            return ResponseEntity.ok(Map.of("id", r.getId(), "status", "HIDDEN"));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/api/{id}/publish")
    @ResponseBody
    public ResponseEntity<?> publish(@PathVariable Long id) {
        return reviewRepository.findById(id).map(r -> {
            r.setStatus(Review.Status.PUBLISHED);
            r.setRemoveReason(null);
            r.setAdminComment(null);
            r.setRemovedBy(null);
            r.setRemovedAt(null);
            reviewRepository.save(r);
            return ResponseEntity.ok(Map.of("id", r.getId(), "status", "PUBLISHED"));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/api/{id}/return")
    @ResponseBody
    public ResponseEntity<?> returnToUser(@PathVariable Long id,
                                          @RequestBody Map<String, Object> body,
                                          Authentication auth) {
        List<String> codes = extractCodes(body.get("codes"));
        String comment = ((String) body.getOrDefault("comment", "")).trim();
        String reasonText = buildReasonText(codes, comment);

        if (reasonText.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Укажите причину или комментарий"));
        }

        return reviewRepository.findById(id).map(r -> {
            r.setStatus(Review.Status.RETURNED);
            r.setRemoveReason(reasonText);
            r.setAdminComment(comment.isEmpty() ? null : comment); // Сохраняем только сам коммент
            r.setRemovedBy(adminName(auth));
            r.setRemovedAt(LocalDateTime.now());
            r.setReturnCount(r.getReturnCount() + 1);
            reviewRepository.save(r);
            return ResponseEntity.ok(Map.of(
                    "id", r.getId(),
                    "status", "RETURNED",
                    "returnCount", r.getReturnCount()));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/api/{id}/remove")
    @ResponseBody
    public ResponseEntity<?> remove(@PathVariable Long id,
                                    @RequestBody Map<String, Object> body,
                                    Authentication auth) {
        return reviewRepository.findById(id).map(r -> {
            List<String> codes = extractCodes(body.get("codes"));
            String comment = ((String) body.getOrDefault("comment", "")).trim();
            String reasonText = buildReasonText(codes, comment);

            if (reasonText.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Укажите причину или комментарий"));
            }

            r.setStatus(Review.Status.REMOVED);
            r.setRemoveReason(reasonText);
            r.setAdminComment(comment.isEmpty() ? null : comment);
            r.setRemovedBy(adminName(auth));
            r.setRemovedAt(LocalDateTime.now());
            r.setText(""); // колонка text в основной БД NOT NULL: пустая строка вместо null // <--- ОЦЕНКА ОСТАЕТСЯ, ТЕКСТ УДАЛЯЕТСЯ

            reviewRepository.save(r);
            return ResponseEntity.ok(Map.of("id", r.getId(), "status", "REMOVED"));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/api/{id}/censor")
    @ResponseBody
    public ResponseEntity<?> censor(@PathVariable Long id,
                                    @RequestBody Map<String, String> body,
                                    Authentication auth) {
        String editedText = body.getOrDefault("editedText", "").trim();
        if (editedText.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Текст не может быть пустым"));
        }
        if (editedText.length() > 500) {
            return ResponseEntity.badRequest().body(Map.of("message", "Текст длиннее 500 символов"));
        }
        return reviewRepository.findById(id).map(r -> {
            r.setText(editedText);
            r.setStatus(Review.Status.PUBLISHED);
            r.setRemoveReason(null);
            r.setAdminComment(null);
            r.setRemovedBy(null);
            r.setRemovedAt(null);
            r.setCensoredBy(adminName(auth));
            r.setCensoredAt(LocalDateTime.now());
            reviewRepository.save(r);
            return ResponseEntity.ok(Map.of("id", r.getId(), "status", "PUBLISHED"));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    @ResponseBody
    public ResponseEntity<?> handleConstraint(org.springframework.dao.DataIntegrityViolationException e) {
        return ResponseEntity.status(409)
                .body(Map.of("message", "Ошибка БД: " + e.getMostSpecificCause().getMessage()));
    }

    @SuppressWarnings("unchecked")
    private static List<String> extractCodes(Object raw) {
        if (raw == null) return List.of();
        if (raw instanceof List<?> list) {
            return list.stream().map(String::valueOf)
                    .filter(s -> RemovalReason.byCode(s) != null)
                    .toList();
        }
        return Arrays.stream(String.valueOf(raw).split(","))
                .map(String::trim)
                .filter(s -> RemovalReason.byCode(s) != null)
                .toList();
    }

    private static String buildReasonText(List<String> codes, String comment) {
        List<String> parts = new ArrayList<>();
        for (String code : codes) {
            RemovalReason rr = RemovalReason.byCode(code);
            if (rr != null) parts.add(rr.getText());
        }
        StringBuilder sb = new StringBuilder();
        if (!parts.isEmpty()) sb.append(String.join("; ", parts)).append(".");
        if (comment != null && !comment.isBlank()) {
            if (sb.length() > 0) sb.append(' ');
            sb.append("Комментарий администратора: ").append(comment);
        }
        return sb.toString().trim();
    }

    private String adminName(Authentication auth) {
        return loginRepository.findByEmail(auth.getName())
                .map(Login::getName).orElse(auth.getName());
    }

    /** Текст с закрытыми звёздочками фрагментами, которые нашёл ИИ (затем поверх — словарная цензура). */
    private static String aiMasked(String text, ReviewAiCheck check) {
        String t = text != null ? text : "";
        if (check == null || !check.isFlagged()) return t;
        return AiProfanityService.mask(t, check.wordList());
    }
}
