package com.social_navigator_ar.digest.web.page;

import com.social_navigator_ar.digest.config.DigestProperties;
import com.social_navigator_ar.digest.integration.CurrentUserProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Делает текущего пользователя доступным во всех Thymeleaf-шаблонах дайджеста.
 */
@ControllerAdvice(basePackages = "com.social_navigator_ar.digest.web.page")
public class GlobalModelAttributes {

    private final CurrentUserProvider currentUserProvider;
    private final DigestProperties properties;

    public GlobalModelAttributes(CurrentUserProvider currentUserProvider, DigestProperties properties) {
        this.currentUserProvider = currentUserProvider;
        this.properties = properties;
    }

    @ModelAttribute("currentUser")
    public Object currentUser() {
        return currentUserProvider.current().orElse(null);
    }

    /** Базовый адрес основного сервиса — для ссылок «На карту» и входа. */
    @ModelAttribute("mainBaseUrl")
    public String mainBaseUrl(HttpServletRequest request) {
        return properties.getMain().baseUrlFor(request);
    }
}
