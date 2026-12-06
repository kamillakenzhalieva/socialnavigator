package com.social_navigator_ar.admin.controller;

import com.social_navigator_ar.admin.dto.UserDetailsDTO;
import com.social_navigator_ar.admin.model.Login;
import com.social_navigator_ar.admin.model.UserProfiles;
import com.social_navigator_ar.admin.repository.LoginRepository;
import com.social_navigator_ar.admin.repository.UserProfilesRepository;
import com.social_navigator_ar.admin.util.PhoneUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Страница «Все пользователи» (таблица). Здесь только ПОДТВЕРЖДЁННЫЕ пользователи: те, кому админ уже
 * позвонил (страница «Верификация»), и все, кто регистрировался до введения верификации.
 */
@Controller
@RequestMapping("/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUsersController {

    /** Строка таблицы. */
    public record UserRow(Long id, String name, String email, String phone, String category,
                          Integer childAge, LocalDateTime createdAt) { }

    private static final Map<String, String> CATEGORY_TITLES = Map.of(
            "educational", "Образовательные потребности",
            "social", "Социальная поддержка",
            "medical", "Медицинские потребности",
            "legal", "Юридическая помощь",
            "psychological", "Психологическая поддержка",
            "commercial", "Коммерческие услуги");

    private final LoginRepository loginRepository;
    private final UserProfilesRepository userProfilesRepository;

    public AdminUsersController(LoginRepository loginRepository,
                                UserProfilesRepository userProfilesRepository) {
        this.loginRepository = loginRepository;
        this.userProfilesRepository = userProfilesRepository;
    }

    @GetMapping
    public String usersPage(Model model, Authentication authentication) {
        Login admin = loginRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("Администратор не найден"));
        model.addAttribute("adminUser", admin);
        model.addAttribute("isSuperAdmin", admin.isSuperAdmin());

        List<UserRow> rows = new ArrayList<>();
        for (Login u : loginRepository.findByIsAdminFalseAndVerifiedTrue()) {
            UserProfiles p = userProfilesRepository.findByUserId(u.getId()).orElse(null);
            String diagnosis = p == null ? null : p.getDiagnosis();
            rows.add(new UserRow(u.getId(), u.getName(), u.getEmail(),
                    p == null ? "" : PhoneUtil.pretty(p.getPhone()),
                    diagnosis == null || diagnosis.isBlank() ? "" : CATEGORY_TITLES.getOrDefault(diagnosis, diagnosis),
                    p == null ? null : p.getChildAge(),
                    u.getCreatedAt()));
        }
        rows.sort((a, b) -> String.valueOf(a.name()).compareToIgnoreCase(String.valueOf(b.name())));
        model.addAttribute("users", rows);
        return "admin-users";
    }

    /**
     * API для модалки «Подробнее». Отдаёт только безопасные поля (без password).
     */
    @GetMapping("/api/{id}")
    @ResponseBody
    public ResponseEntity<UserDetailsDTO> getUserDetails(@PathVariable Long id) {
        return loginRepository.findById(id)
                .filter(u -> !u.isAdmin())
                .map(u -> {
                    UserProfiles p = userProfilesRepository.findByUserId(u.getId()).orElse(null);
                    return ResponseEntity.ok(new UserDetailsDTO(
                            u.getId(),
                            u.getName(),
                            u.getEmail(),
                            p != null ? PhoneUtil.pretty(p.getPhone()) : null,
                            p != null ? p.getDiagnosis() : null,
                            p != null ? p.getChildAge() : null
                    ));
                })
                .orElse(ResponseEntity.notFound().build());
    }
}
