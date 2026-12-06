package com.social_navigator_ar.digest.config;

import com.social_navigator_ar.digest.integration.SharedSessionAuthFilter;
import com.social_navigator_ar.digest.integration.SharedSessionService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final DigestProperties properties;

    public SecurityConfig(DigestProperties properties) {
        this.properties = properties;
    }

    /**
     * Фильтр читает общую session cookie основного сервиса и наполняет SecurityContext дайджеста.
     * Своей формы логина нет, собственных HTTP-сессий дайджест не создаёт.
     */
    @Bean
    public SharedSessionAuthFilter sharedSessionAuthFilter(SharedSessionService sessionService) {
        return new SharedSessionAuthFilter(sessionService, properties);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SharedSessionAuthFilter sharedSessionAuthFilter)
            throws Exception {
        CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepository.setCookieName("DIGEST-XSRF-TOKEN");
        csrfRepository.setCookiePath("/");
        http
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Статика и публичная витрина
                        .requestMatchers("/digest/css/**", "/digest/js/**", "/digest/img/**",
                                "/css/**", "/js/**", "/favicon.ico").permitAll()
                        .requestMatchers("/api/digest/events/**", "/api/digest/categories").permitAll()
                        .requestMatchers("/digest", "/digest/", "/digest/events/**", "/digest/login-required").permitAll()
                        // Проверка билета по QR-коду доступна организатору
                        .requestMatchers("/digest/t/**", "/api/digest/organizer/**", "/digest/organizer/**")
                        .hasRole("PROVIDER")
                        // Кабинет организатора и покупки требуют входа
                        .requestMatchers("/api/digest/markers/**", "/api/digest/orders/**",
                                "/api/digest/me/**", "/api/digest/tickets/**",
                                "/digest/my-tickets").authenticated()
                        .anyRequest().permitAll()
                )
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, ex) -> {
                            if (request.getRequestURI().startsWith("/api/")) {
                                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                                response.setContentType("application/json;charset=UTF-8");
                                response.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"Требуется вход\"}");
                            } else {
                                response.sendRedirect(properties.getMain().baseUrlFor(request) + "/login");
                            }
                        })
                        .accessDeniedHandler((request, response, ex) -> {
                            if (request.getRequestURI().startsWith("/api/")) {
                                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                                response.setContentType("application/json;charset=UTF-8");
                                response.getWriter().write(ex instanceof org.springframework.security.web.csrf.CsrfException
                                        ? "{\"error\":\"CSRF_INVALID\",\"message\":\"Срок действия защиты формы истёк. Обновите страницу и попробуйте снова.\"}"
                                        : "{\"error\":\"FORBIDDEN\",\"message\":\"Недостаточно прав\"}");
                            } else {
                                response.sendRedirect("/digest?error=forbidden");
                            }
                        })
                )
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfRepository)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                )
                .addFilterBefore(sharedSessionAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new CsrfCookieFilter(), org.springframework.security.web.csrf.CsrfFilter.class);

        return http.build();
    }
}
