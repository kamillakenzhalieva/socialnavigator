package com.social_navigator_ar.demo.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Переадресация на микросервис «Дайджест мероприятий».
 *
 * Основной сервис работает на своём порту (8086), дайджест — на 8087, поэтому
 * кнопка на карте ведёт на относительный адрес /digest. При локальном запуске
 * сохраняем имя хоста из запроса: cookie SESSION привязана к хосту, а не порту.
 * Внешний адрес микросервиса при необходимости задаётся через digest.base-url.
 *
 * В продакшене с reverse proxy маршрут /digest/** уходит на микросервис напрямую,
 * и переадресация не срабатывает.
 */
@Controller
public class DigestRedirectController {

    private final String digestBaseUrl;
    private final int digestPort;

    public DigestRedirectController(@Value("${digest.base-url:}") String digestBaseUrl,
                                    @Value("${digest.port:8087}") int digestPort) {
        this.digestBaseUrl = digestBaseUrl.endsWith("/")
                ? digestBaseUrl.substring(0, digestBaseUrl.length() - 1)
                : digestBaseUrl;
        this.digestPort = digestPort;
    }

    @GetMapping({"/digest", "/digest/**"})
    public String redirectToDigest(HttpServletRequest request) {
        String baseUrl = digestBaseUrl;
        if (baseUrl.isBlank()) {
            String host = request.getServerName();
            if (host.contains(":") && !host.startsWith("[")) {
                host = "[" + host + "]";
            }
            baseUrl = request.getScheme() + "://" + host + ":" + digestPort;
        }
        StringBuilder target = new StringBuilder(baseUrl).append(request.getRequestURI());
        String query = request.getQueryString();
        if (query != null && !query.isBlank()) {
            target.append('?').append(query);
        }
        return "redirect:" + target;
    }
}
