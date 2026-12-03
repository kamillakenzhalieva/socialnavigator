package com.social_navigator_ar.demo.config;

import com.social_navigator_ar.demo.repository.LoginRepository;
import com.social_navigator_ar.demo.service.UserDetailsServiceImpl;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public UserDetailsService userDetailsService(LoginRepository loginRepository) {
        return new UserDetailsServiceImpl(loginRepository);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder);
        return authProvider;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/",
                                "/login**",
                                "/register**",
                                "/css/**",
                                "/js/**",
                                "/images/**",
                                "/uploads/**",
                                "/api/map-points",
                                "/check-auth",
                                "/check-admin",
                                "/api/reviews/marker/**"
                        ).permitAll()
                        .requestMatchers("/api/map-points/{id}/increment-view").permitAll()
                        // Кнопка на карте: переход в микросервис «Дайджест мероприятий» (порт 8087)
                        .requestMatchers("/digest", "/digest/**").permitAll()
                        .requestMatchers("/api/upload/photo").authenticated()
                        .requestMatchers("/cabinet", "/cabinet/**").authenticated()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/admin/verifications", "/api/admin/verifications/**").hasRole("ADMIN")
                        .requestMatchers("/api/chat/**").authenticated()
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/login?error=true")
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout=true")
                        .invalidateHttpSession(true)
                        .deleteCookies("SESSION")
                        .permitAll()
                )
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, ex) -> {
                            if (request.getRequestURI().substring(request.getContextPath().length()).startsWith("/api/admin/verifications")) {
                                response.setStatus(401);
                                response.setContentType("application/json;charset=UTF-8");
                                response.getWriter().write("{\"code\":\"UNAUTHORIZED\",\"message\":\"Требуется вход администратора\"}");
                            } else if (request.getRequestURI().startsWith("/api/")) {
                                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
                            } else {
                                response.sendRedirect("/login");
                            }
                        })
                        .accessDeniedHandler((request, response, ex) -> {
                            if (request.getRequestURI().substring(request.getContextPath().length()).startsWith("/api/admin/verifications")) {
                                boolean csrfFailure = ex instanceof org.springframework.security.web.csrf.CsrfException;
                                response.setStatus(403);
                                response.setContentType("application/json;charset=UTF-8");
                                response.getWriter().write(csrfFailure
                                        ? "{\"code\":\"CSRF_INVALID\",\"message\":\"Получите новый CSRF-токен\"}"
                                        : "{\"code\":\"FORBIDDEN\",\"message\":\"Требуется роль ADMIN\"}");
                            } else {
                                new org.springframework.security.web.access.AccessDeniedHandlerImpl().handle(request, response, ex);
                            }
                        })
                )
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .ignoringRequestMatchers(
                                new AntPathRequestMatcher("/admin/markers/delete", "POST"),
                                new AntPathRequestMatcher("/api/reviews/**"),
                                new AntPathRequestMatcher("/api/chat/**"),
                                new AntPathRequestMatcher("/api/map-points/**/increment-view", "POST"),
                                new AntPathRequestMatcher("/api/upload/photo", "POST")
                        )
                );

        return http.build();
    }
}
