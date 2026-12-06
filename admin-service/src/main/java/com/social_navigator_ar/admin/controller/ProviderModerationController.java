package com.social_navigator_ar.admin.controller;

import com.social_navigator_ar.admin.model.Login;
import com.social_navigator_ar.admin.repository.LoginRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Страницы модерации анкет организаций и специалистов.
 *
 * Данных здесь нет: страница в браузере работает с REST API верификации основного сервиса
 * (/api/admin/verifications), который отдаёт анкеты, поданные пользователями из личного кабинета,
 * и принимает решения «одобрить» / «отклонить с причиной». Поэтому админка должна открываться на том же
 * origin, что и основной сервис (через шлюз), — тогда работают общая сессия SESSION и CSRF без CORS.
 */
@Controller
@PreAuthorize("hasRole('ADMIN')")
public class ProviderModerationController {

    private final LoginRepository loginRepository;

    public ProviderModerationController(LoginRepository loginRepository) {
        this.loginRepository = loginRepository;
    }

    @GetMapping("/admin/organizations/moderation")
    public String organizations(Model model, Authentication auth) {
        return page(model, auth, "ORGANIZATION", "Модерация организаций",
                "Анкеты организаций, поданные из личного кабинета, и их документы.", "moderation");
    }

    @GetMapping("/admin/specialists/requests")
    public String specialists(Model model, Authentication auth) {
        return page(model, auth, "SPECIALIST", "Заявки специалистов",
                "Анкеты специалистов, поданные из личного кабинета, и их документы.", "requests");
    }

    private String page(Model model, Authentication auth, String kind, String title, String subtitle, String active) {
        Login admin = loginRepository.findByEmail(auth.getName()).orElseThrow();
        model.addAttribute("adminUser", admin);
        model.addAttribute("isSuperAdmin", admin.isSuperAdmin());
        model.addAttribute("kind", kind);
        model.addAttribute("pageTitle", title);
        model.addAttribute("pageSubtitle", subtitle);
        model.addAttribute("active", active);
        return "admin-provider-moderation";
    }
}
