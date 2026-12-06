package com.social_navigator_ar.digest.web.page;

import com.social_navigator_ar.digest.config.DigestProperties;
import com.social_navigator_ar.digest.domain.enums.EventCategory;
import com.social_navigator_ar.digest.integration.CurrentUserProvider;
import com.social_navigator_ar.digest.integration.DigestUser;
import com.social_navigator_ar.digest.integration.MarkerDirectory;
import com.social_navigator_ar.digest.service.CatalogService;
import com.social_navigator_ar.digest.service.OrganizerService;
import com.social_navigator_ar.digest.service.TicketViewService;
import com.social_navigator_ar.digest.web.dto.PagedEventsDto;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Thymeleaf-страницы дайджеста.
 */
@Controller
@RequestMapping("/digest")
public class DigestPageController {

    private final CatalogService catalogService;
    private final TicketViewService ticketViewService;
    private final OrganizerService organizerService;
    private final MarkerDirectory markerDirectory;
    private final CurrentUserProvider currentUserProvider;
    private final DigestProperties properties;

    public DigestPageController(CatalogService catalogService,
                                TicketViewService ticketViewService,
                                OrganizerService organizerService,
                                MarkerDirectory markerDirectory,
                                CurrentUserProvider currentUserProvider,
                                DigestProperties properties) {
        this.catalogService = catalogService;
        this.ticketViewService = ticketViewService;
        this.organizerService = organizerService;
        this.markerDirectory = markerDirectory;
        this.currentUserProvider = currentUserProvider;
        this.properties = properties;
    }

    @GetMapping
    public String index(@RequestParam(required = false) String category,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                        @RequestParam(required = false, defaultValue = "false") boolean free,
                        @RequestParam(required = false) String q,
                        Model model) {
        EventCategory categoryEnum = parseCategory(category);
        LocalDateTime fromDateTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toDateTime = to == null ? null : to.atTime(LocalTime.MAX);
        PagedEventsDto page = catalogService.search(categoryEnum, fromDateTime, toDateTime, free, q, 0, 60);

        model.addAttribute("events", page.items());
        model.addAttribute("total", page.total());
        model.addAttribute("categories", catalogService.categories());
        model.addAttribute("commissionPercent", properties.getCommission().getRate()
                .multiply(java.math.BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString());
        model.addAttribute("filter", new FilterView(category, from, to, free, q));
        return "digest/index";
    }

    @GetMapping("/events/{id}")
    public String event(@PathVariable Long id, Model model) {
        model.addAttribute("event", catalogService.getDetail(id));
        model.addAttribute("commissionPercent", properties.getCommission().getRate()
                .multiply(java.math.BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString());
        return "digest/event";
    }

    @GetMapping("/my-tickets")
    public String myTickets(Model model) {
        DigestUser user = currentUserProvider.require();
        model.addAttribute("tickets", ticketViewService.myTickets(user.userId()));
        return "digest/my-tickets";
    }

    /** Кабинет организатора. Используется и как отдельная страница, и как embed во вкладке ЛК. */
    @GetMapping("/organizer")
    public String organizer(@RequestParam(required = false, defaultValue = "false") boolean embed, Model model) {
        DigestUser user = currentUserProvider.require();
        model.addAttribute("embed", embed);
        model.addAttribute("categories", catalogService.categories());
        model.addAttribute("isProvider", user.isVerifiedProvider());
        if (user.isVerifiedProvider()) {
            model.addAttribute("events", organizerService.myEvents(user));
            model.addAttribute("markers", markerDirectory.findPublished(null, 50));
            if (user.markerId() != null) {
                markerDirectory.findById(user.markerId()).ifPresent(m -> model.addAttribute("ownerMarker", m));
            }
        }
        return "digest/organizer";
    }

    /** Страница проверки билета по QR-коду для организатора. */
    @GetMapping("/t/{code}")
    public String checkin(@PathVariable String code, Model model) {
        DigestUser user = currentUserProvider.require();
        model.addAttribute("ticket", ticketViewService.requireAccessible(code, user.userId()));
        return "digest/checkin";
    }

    /** Подсказка для анонимного пользователя: вход выполняется в основном сервисе. */
    @GetMapping("/login-required")
    public String loginRequired(HttpServletRequest request, Model model) {
        model.addAttribute("mainLoginUrl", properties.getMain().baseUrlFor(request) + "/login");
        return "digest/login-required";
    }

    private EventCategory parseCategory(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        try {
            return EventCategory.valueOf(category.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Значения фильтров для подстановки в форму. */
    public record FilterView(String category, LocalDate from, LocalDate to, boolean free, String q) {
    }
}
