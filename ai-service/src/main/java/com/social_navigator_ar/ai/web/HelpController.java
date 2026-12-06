package com.social_navigator_ar.ai.web;

import com.social_navigator_ar.ai.bot.SiteKnowledge;
import com.social_navigator_ar.ai.session.SharedSession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Страница «Помощь»: вопросы и ответы, чат-бот, связь с администратором. Открыта всем, в том числе гостям. */
@Controller
public class HelpController {

    private final SharedSession session;

    /** Корпоративный номер администратора (application.properties: site.contact.phone). */
    @Value("${site.contact.phone:+7 (8512) 00-00-00}")
    private String contactPhone;

    @Value("${site.contact.hours:Пн–Пт, 9:00–18:00 (по Астрахани)}")
    private String contactHours;

    @Value("${main.base-url:}")
    private String mainBaseUrl;

    @Value("${main.port:8086}")
    private int mainPort;

    public HelpController(SharedSession session) {
        this.session = session;
    }

    /**
     * Если страницу помощи открыли напрямую на порту сервиса (а не через шлюз :8080), ссылки «на карту» и
     * «войти» ведут на пути основного сервиса, которых здесь нет. Отправляем их на основной сервис.
     */
    @GetMapping({"/", "/login", "/register", "/cabinet"})
    public String toMainSite(HttpServletRequest request) {
        String base = mainBaseUrl;
        if (base == null || base.isBlank()) {
            String host = request.getServerName();
            if (host.contains(":") && !host.startsWith("[")) host = "[" + host + "]";
            base = request.getScheme() + "://" + host + ":" + mainPort;
        }
        return "redirect:" + (base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + request.getRequestURI();
    }

    @GetMapping("/help")
    public String help(Model model, HttpServletRequest request) {
        model.addAttribute("faq", SiteKnowledge.FAQ);
        model.addAttribute("contactPhone", contactPhone);
        model.addAttribute("contactPhoneLink", "tel:" + contactPhone.replaceAll("[^+\\d]", ""));
        model.addAttribute("contactHours", contactHours);
        model.addAttribute("loggedIn", session.currentUser(request).isPresent());
        return "help";
    }
}
