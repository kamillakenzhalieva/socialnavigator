package com.social_navigator_ar.demo.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Переадресация на страницу помощи и чат-бота (микросервис ai-service, порт 8090).
 * Работает по тому же принципу, что и DigestRedirectController: при прямом заходе на основной
 * сервис (порт 8086) сохраняем хост из запроса, чтобы cookie SESSION дошла до ai-service.
 * За шлюзом (порт 8080) маршрут /help/** уходит в ai-service напрямую, и этот контроллер не срабатывает.
 */
@Controller
public class HelpRedirectController {

    private final String aiBaseUrl;
    private final int aiPort;

    public HelpRedirectController(@Value("${ai.base-url:}") String aiBaseUrl,
                                  @Value("${ai.port:8090}") int aiPort) {
        this.aiBaseUrl = aiBaseUrl.endsWith("/") ? aiBaseUrl.substring(0, aiBaseUrl.length() - 1) : aiBaseUrl;
        this.aiPort = aiPort;
    }

    @GetMapping({"/help", "/help/**"})
    public String redirectToHelp(HttpServletRequest request) {
        String baseUrl = aiBaseUrl;
        if (baseUrl.isBlank()) {
            String host = request.getServerName();
            if (host.contains(":") && !host.startsWith("[")) {
                host = "[" + host + "]";
            }
            baseUrl = request.getScheme() + "://" + host + ":" + aiPort;
        }
        return "redirect:" + baseUrl + request.getRequestURI();
    }
}
