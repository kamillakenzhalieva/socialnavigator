package com.social_navigator_ar.admin.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Создаёт CSRF-токен ДО отрисовки страницы.
 * Spring Security 6 создаёт токен лениво — в момент первого обращения к нему. Страницы админки большие
 * (ответ уходит браузеру частями), и к моменту, когда шаблон доходит до токена, заголовки уже отправлены:
 * cookie XSRF-TOKEN не записывается, токен на странице не совпадает с cookie, и любой POST (выход, кнопка
 * со звонком и др.) получает 403. Фильтр форсирует создание токена и запись cookie в самом начале запроса.
 */
public class CsrfCookieFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (csrfToken != null) {
            csrfToken.getToken();
        }
        chain.doFilter(request, response);
    }
}
