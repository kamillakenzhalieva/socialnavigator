package com.social_navigator_ar.demo.controller;

import com.social_navigator_ar.demo.model.Login;
import com.social_navigator_ar.demo.repository.LoginRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@RestController
public class AuthStatusController {

    private final LoginRepository loginRepository;

    public AuthStatusController(LoginRepository loginRepository) {
        this.loginRepository = loginRepository;
    }

    @GetMapping("/check-auth")
    public Map<String, Object> checkAuth() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean isAuthenticated = authentication != null &&
                authentication.isAuthenticated() &&
                !(authentication.getPrincipal() instanceof String && authentication.getPrincipal().equals("anonymousUser"));

        Map<String, Object> response = new HashMap<>();
        response.put("authenticated", isAuthenticated);
        if (isAuthenticated) {
            loginRepository.findByEmail(authentication.getName()).ifPresent(user -> {
                response.put("accountType", user.getAccountType() != null ? user.getAccountType().name() : "PARENT");
                response.put("isAdmin", user.isAdmin());
            });
        }
        return response;
    }

    @GetMapping("/check-admin")
    public Map<String, Object> checkAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        Map<String, Object> response = new HashMap<>(Collections.singletonMap("isAdmin", false));

        if (authentication != null && authentication.isAuthenticated()) {
            boolean isAdmin = authentication.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

            response.put("isAdmin", isAdmin);
            response.put("authorities", authentication.getAuthorities());
        }

        return response;
    }
}
