package com.social_navigator_ar.admin.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Страницы входа и главная принадлежат основному сервису. Если админку открыли напрямую на порту 8089
 * (мимо шлюза :8080), ссылки «на главную» и «войти» отправляем на основной сервис.
 */
@Controller
public class MainSiteRedirectController {

    @Value("${main.base-url:}")
    private String mainBaseUrl;

    @Value("${main.port:8086}")
    private int mainPort;

    @GetMapping({"/", "/login", "/register"})
    public String toMainSite(HttpServletRequest request) {
        String base = mainBaseUrl;
        if (base == null || base.isBlank()) {
            String host = request.getServerName();
            if (host.contains(":") && !host.startsWith("[")) host = "[" + host + "]";
            base = request.getScheme() + "://" + host + ":" + mainPort;
        }
        return "redirect:" + (base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + request.getRequestURI();
    }
}
