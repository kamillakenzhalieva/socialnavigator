package com.social_navigator_ar.landings.config;

import com.social_navigator_ar.landings.auth.SharedSessionAuthFilter;
import com.social_navigator_ar.landings.auth.SharedSessionReader;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SharedSessionReader reader,
                                            @Value("${landings.session.cookie-name:SESSION}") String cookieName)
            throws Exception {
        CookieCsrfTokenRepository csrfTokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfTokens.setCookieName("LANDINGS-XSRF-TOKEN");
        csrfTokens.setHeaderName("X-LANDINGS-XSRF-TOKEN");
        csrfTokens.setCookiePath("/landings");
        http.formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/pages/**", "/landings/media/**", "/error").permitAll()
                        // React webjars — публичные скрипты (иначе gateway/main отдаёт JSON 404/403)
                        .requestMatchers("/webjars/**").permitAll()
                        .requestMatchers("/landings/api/me", "/landings/api/csrf").authenticated()
                        // Конструктор: провайдер или админ
                        .requestMatchers("/landings/api/my/**", "/landings/api/landings/**",
                                "/landings/editor", "/landings/editor/**")
                        .hasAnyRole("PROVIDER", "ADMIN")
                        .anyRequest().denyAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, failure) ->
                                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED"))
                        .accessDeniedHandler((request, response, failure) ->
                                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                                        failure instanceof CsrfException ? "CSRF_INVALID" : "FORBIDDEN")))
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                .addFilterBefore(new SharedSessionAuthFilter(reader, cookieName),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void writeError(HttpServletResponse response, int status, String code)
            throws java.io.IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"" + code + "\"}");
    }
}
