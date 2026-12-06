package com.social_navigator_ar.admin.controller;

import com.social_navigator_ar.admin.model.AdminNotification;
import com.social_navigator_ar.admin.model.ImportRun;
import com.social_navigator_ar.admin.model.ImportedVacancy;
import com.social_navigator_ar.admin.model.Login;
import com.social_navigator_ar.admin.model.Review;
import com.social_navigator_ar.admin.provider.ProviderStats;
import com.social_navigator_ar.admin.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.ui.Model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Данные, которые нужны ВСЕМ страницам админ-панели:
 *   • navBadges — настоящие числа на пунктах бокового меню (раньше там стояли выдуманные 17, 5, 8, 6);
 *   • на главной (/admin/panel) — карточки «Требует внимания», итоговые числа и лента событий.
 * Считается только для обычных запросов страниц (браузер просит text/html), на fetch/JSON-запросы не тратится.
 */
@ControllerAdvice
public class AdminModelAdvice {

    public record Card(String title, String hint, long count, String href, String icon) { }
    public record Event(String category, String categoryTitle, String icon, String text, String time) { }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", new Locale("ru"));
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final LoginRepository logins;
    private final ProviderStats providers;
    private final ReviewRepository reviews;
    private final MarkerRepository markers;
    private final ImportRunRepository importRuns;
    private final ImportedVacancyRepository importVacancies;
    private final AdminNotificationRepository notifications;

    public AdminModelAdvice(LoginRepository logins, ProviderStats providers, ReviewRepository reviews,
                            MarkerRepository markers, ImportRunRepository importRuns,
                            ImportedVacancyRepository importVacancies, AdminNotificationRepository notifications) {
        this.logins = logins;
        this.providers = providers;
        this.reviews = reviews;
        this.markers = markers;
        this.importRuns = importRuns;
        this.importVacancies = importVacancies;
        this.notifications = notifications;
    }

    @ModelAttribute
    public void adminAttributes(HttpServletRequest request, Model model, Authentication authentication) {
        String uri = request.getRequestURI();
        if (authentication == null || uri == null || !uri.startsWith("/admin") || !"GET".equals(request.getMethod())) return;
        String accept = request.getHeader("Accept");
        if (accept == null || !accept.contains("text/html")) return;
        try {
            Login admin = logins.findByEmail(authentication.getName()).orElse(null);
            if (admin == null) return;

            long verification = logins.countByIsAdminFalseAndVerifiedFalseAndVerificationClaimedByIsNull()
                    + logins.countByIsAdminFalseAndVerifiedFalseAndVerificationClaimedBy(admin.getId());
            long orgs = providers.count("ORGANIZATION", "PENDING");
            long requests = providers.count("SPECIALIST", "PENDING");
            long reviewsPending = reviews.countByStatus(Review.Status.PENDING_REVIEW);
            long importNew = 0;
            ImportRun last = importRuns.findFirstByOrderByStartedAtDesc().orElse(null);
            if (last != null && last.getStartedAt() != null) {
                importNew = importVacancies.countByFoundAtGreaterThanEqualAndStatusIn(last.getStartedAt(),
                        List.of(ImportedVacancy.Status.NEW, ImportedVacancy.Status.VIEWED));
            }

            Map<String, Long> badges = new HashMap<>();
            badges.put("verification", verification);
            badges.put("orgs", orgs);
            badges.put("requests", requests);
            badges.put("reviews", reviewsPending);
            badges.put("import", importNew);
            model.addAttribute("navBadges", badges);

            if (uri.equals("/admin/panel") || uri.equals("/admin/panel/")) {
                addHome(model, badges);
            }
        } catch (Exception ignored) {
            // значки — вспомогательные: если что-то пошло не так, страница всё равно откроется
        }
    }

    private void addHome(Model model, Map<String, Long> b) {
        List<Card> cards = List.of(
                new Card("Верификация", "ждут звонка", b.get("verification"), "/admin/users/verification", "user-check-b"),
                new Card("Модерация организаций", "анкет на проверку", b.get("orgs"), "/admin/organizations/moderation", "building-b"),
                new Card("Заявки специалистов", "анкет на проверку", b.get("requests"), "/admin/specialists/requests", "user-md-b"),
                new Card("Отзывы", "ждут проверки", b.get("reviews"), "/admin/reviews/moderation", "comments-b"),
                new Card("Импорт данных", "новых кандидатов с последнего запуска", b.get("import"), "/admin/import", "import-b"));
        model.addAttribute("homeCards", cards);

        Map<String, Long> totals = new LinkedHashMap<>();
        totals.put("Пользователей", logins.countByIsAdminFalseAndVerifiedTrue());
        totals.put("Организаций на карте", markers.count());
        totals.put("Специалистов в реестре",
                providers.count("SPECIALIST", "VERIFIED"));
        totals.put("Опубликованных отзывов", reviews.countByStatus(Review.Status.PUBLISHED));
        model.addAttribute("homeTotals", totals);

        LocalDate today = LocalDate.now();
        Map<String, List<Event>> groups = new LinkedHashMap<>();
        int count = 0;
        for (AdminNotification n : notifications.findAll(
                PageRequest.of(0, 60, Sort.by(Sort.Direction.DESC, "createdAt"))).getContent()) {
            LocalDateTime at = n.getCreatedAt();
            if (at == null) continue;
            String day = at.toLocalDate().equals(today) ? "Сегодня"
                    : at.toLocalDate().equals(today.minusDays(1)) ? "Вчера" : at.format(DAY);
            groups.computeIfAbsent(day, k -> new ArrayList<>()).add(toEvent(n, at));
            count++;
        }
        model.addAttribute("homeEventGroups", groups);
        model.addAttribute("homeEventCount", count);
    }

    private static Event toEvent(AdminNotification n, LocalDateTime at) {
        String t = n.getType() == null ? "" : n.getType().toUpperCase(Locale.ROOT);
        String cat, title, icon;
        if (t.startsWith("USER")) { cat = "users"; title = "Пользователи"; icon = "users-b"; }
        else if (t.contains("REVIEW")) { cat = "reviews"; title = "Отзывы"; icon = "comments-b"; }
        else if (t.startsWith("IMPORT")) { cat = "import"; title = "Импорт"; icon = "import-b"; }
        else if (t.contains("SPECIALIST")) { cat = "specialists"; title = "Специалисты"; icon = "user-md-b"; }
        else if (t.contains("MARKER") || t.contains("ORG") || t.contains("APPLICATION")) { cat = "orgs"; title = "Организации"; icon = "building-b"; }
        else { cat = "other"; title = "Прочее"; icon = "bell-b"; }
        return new Event(cat, title, icon, n.getText(), at.format(TIME));
    }
}
