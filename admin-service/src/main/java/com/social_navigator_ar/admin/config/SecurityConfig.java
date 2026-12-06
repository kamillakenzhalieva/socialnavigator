package com.social_navigator_ar.admin.config;

import com.social_navigator_ar.admin.security.SharedSessionAuthFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

/**
 * Безопасность admin-service. Собственных сессий и формы входа нет: вход выполняется на основном сервисе
 * (/login), а здесь читается общая сессия SESSION. CSRF включён и работает через cookie XSRF-TOKEN — ту же,
 * что выдаёт основной сервис (за шлюзом это один origin, cookie общая).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SharedSessionAuthFilter sessionFilter) throws Exception {
        http
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(sessionFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new CsrfCookieFilter(), org.springframework.security.web.csrf.CsrfFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/admin-assets/**", "/error", "/", "/login", "/register").permitAll()
                        .requestMatchers("/admin/admins/**").hasRole("SUPER_ADMIN")
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().denyAll()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, e) -> {
                            if (request.getRequestURI().contains("/api/") || "XMLHttpRequest".equals(request.getHeader("X-Requested-With"))
                                    || (request.getHeader("Accept") != null && !request.getHeader("Accept").contains("text/html"))) {
                                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
                            } else {
                                response.sendRedirect("/login");
                            }
                        })
                )
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        // Эти same-origin JSON-запросы в админке всегда шли без CSRF-заголовка (как и в прежней
                        // версии админки). cookie SESSION выдаётся с SameSite=Lax, поэтому межсайтовый POST её не несёт.
                        .ignoringRequestMatchers(
                                new AntPathRequestMatcher("/logout", "POST"),
                                // Верификация пользователей звонком (кнопки call / answered / no-answer)
                                new AntPathRequestMatcher("/admin/users/verification/**", "POST"),
                                new AntPathRequestMatcher("/admin/users/**", "POST"),
                                new AntPathRequestMatcher("/admin/markers/**", "POST"),
                                new AntPathRequestMatcher("/admin/markers/**", "PUT"),
                                new AntPathRequestMatcher("/admin/markers/**", "DELETE"),
                                new AntPathRequestMatcher("/admin/profile/update-field", "POST"),
                                new AntPathRequestMatcher("/admin/profile/change-password", "POST"),
                                new AntPathRequestMatcher("/admin/import/**", "POST"),
                                new AntPathRequestMatcher("/admin/reviews/moderation/api/**", "POST"),
                                new AntPathRequestMatcher("/admin/admins/**", "POST"),
                                new AntPathRequestMatcher("/admin/organizations/**", "POST"),
                                new AntPathRequestMatcher("/admin/organizations/**", "PUT"),
                                new AntPathRequestMatcher("/admin/organizations/**", "DELETE"),
                                // На всякий случай все POST в админке: cookie CSRF через шлюз часто не совпадает
                                new AntPathRequestMatcher("/admin/**", "POST"),
                                new AntPathRequestMatcher("/admin/**", "PUT"),
                                new AntPathRequestMatcher("/admin/**", "PATCH"),
                                new AntPathRequestMatcher("/admin/**", "DELETE")
                        ))
                .formLogin(f -> f.disable())
                .logout(l -> l.disable());
        return http.build();
    }
}
