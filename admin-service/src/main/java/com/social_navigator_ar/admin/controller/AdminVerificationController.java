package com.social_navigator_ar.admin.controller;

import com.social_navigator_ar.admin.model.Login;
import com.social_navigator_ar.admin.model.UserProfiles;
import com.social_navigator_ar.admin.repository.LoginRepository;
import com.social_navigator_ar.admin.repository.UserProfilesRepository;
import com.social_navigator_ar.admin.service.AdminNotificationService;
import com.social_navigator_ar.admin.util.PhoneUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Верификация новых пользователей звонком администратора.
 *
 * Как это работает:
 *   1. В таблице — пользователи, которые зарегистрировались и ждут звонка (ФИО и телефон из регистрации).
 *   2. Админ нажимает круглую кнопку со звонком: пользователь «закрепляется» за ним — встаёт наверх таблицы
 *      и виден ТОЛЬКО этому админу (у остальных он пропадает, чтобы никто не позвонил дважды).
 *   3. У закреплённого две кнопки: ✓ «ответил» — пользователь подтверждён, строка исчезает отсюда и он
 *      появляется во «Все пользователи» (и может войти); ✕ «не ответил» — закрепление снимается, пользователь
 *      возвращается в общий список к остальным.
 */
@Controller
@RequestMapping("/admin/users/verification")
@PreAuthorize("hasRole('ADMIN')")
public class AdminVerificationController {

    /** Строка таблицы. */
    public record Row(Long id, String name, String email, String phone, String phoneLink,
                      LocalDateTime createdAt, LocalDateTime claimedAt) { }

    private final LoginRepository loginRepository;
    private final UserProfilesRepository profiles;
    private final AdminNotificationService notifications;

    public AdminVerificationController(LoginRepository loginRepository, UserProfilesRepository profiles,
                                       AdminNotificationService notifications) {
        this.loginRepository = loginRepository;
        this.profiles = profiles;
        this.notifications = notifications;
    }

    @GetMapping
    public String page(Model model, Authentication authentication) {
        Login admin = loginRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("Администратор не найден"));
        model.addAttribute("adminUser", admin);
        model.addAttribute("isSuperAdmin", admin.isSuperAdmin());

        List<Row> pinned = new ArrayList<>();
        List<Row> queue = new ArrayList<>();
        for (Login u : loginRepository.findByIsAdminFalseAndVerifiedFalseOrderByCreatedAtAsc()) {
            Long owner = u.getVerificationClaimedBy();
            if (owner != null && !owner.equals(admin.getId())) continue;   // закреплён за другим админом — не показываем
            Row row = toRow(u);
            if (owner != null) pinned.add(row); else queue.add(row);
        }
        pinned.sort(Comparator.comparing(Row::claimedAt, Comparator.nullsLast(Comparator.naturalOrder())));
        model.addAttribute("pinned", pinned);
        model.addAttribute("queue", queue);
        return "admin-verification";
    }

    /** Кнопка со звонком: закрепить пользователя за собой. */
    @PostMapping("/{id}/call")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> call(@PathVariable Long id, Authentication authentication) {
        Login admin = loginRepository.findByEmail(authentication.getName()).orElse(null);
        if (admin == null) return ResponseEntity.status(403).body(Map.of("message", "Нет доступа"));
        int changed = loginRepository.claimVerification(id, admin.getId(), LocalDateTime.now());
        if (changed == 1) return ResponseEntity.ok(Map.of("status", "pinned"));
        return loginRepository.findById(id).map(u -> Objects.equals(u.getVerificationClaimedBy(), admin.getId()) && !u.isVerified()
                ? ResponseEntity.ok(Map.<String, Object>of("status", "pinned"))
                : ResponseEntity.status(409).body(Map.<String, Object>of(
                        "message", "Этого пользователя уже взял другой администратор или он уже подтверждён")))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** ✓ «Ответил»: пользователь подтверждён. */
    @PostMapping("/{id}/answered")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> answered(@PathVariable Long id, Authentication authentication) {
        return ownerAction(id, authentication, true);
    }

    /** ✕ «Не ответил»: закрепление снимается, пользователь возвращается в общий список. */
    @PostMapping("/{id}/no-answer")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> noAnswer(@PathVariable Long id, Authentication authentication) {
        return ownerAction(id, authentication, false);
    }

    private ResponseEntity<Map<String, Object>> ownerAction(Long id, Authentication authentication, boolean answered) {
        Login admin = loginRepository.findByEmail(authentication.getName()).orElse(null);
        if (admin == null) return ResponseEntity.status(403).body(Map.of("message", "Нет доступа"));
        return loginRepository.findById(id).map(u -> {
            if (u.isVerified() || !Objects.equals(u.getVerificationClaimedBy(), admin.getId())) {
                return ResponseEntity.status(409).body(Map.<String, Object>of("message", "Действие недоступно"));
            }
            u.setVerificationClaimedBy(null);
            u.setVerificationClaimedAt(null);
            if (answered) {
                u.setVerified(true);
                u.setVerifiedAt(LocalDateTime.now());
                u.setVerifiedBy(admin.getName());
                loginRepository.save(u);
                notifications.record("USER_VERIFIED", "Пользователь «" + u.getName() + "» подтверждён звонком (админ " + admin.getName() + ")");
            } else {
                loginRepository.save(u);
                notifications.record("USER_NO_ANSWER", "Не дозвонились до «" + u.getName() + "» (админ " + admin.getName() + ") — вернулся в очередь");
            }
            return ResponseEntity.ok(Map.<String, Object>of("status", answered ? "verified" : "released"));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    private Row toRow(Login u) {
        String phone = profiles.findByUserId(u.getId()).map(UserProfiles::getPhone).orElse(null);
        String pretty = PhoneUtil.pretty(phone);
        String link = phone == null ? "" : "tel:" + phone.replaceAll("[^+\\d]", "");
        return new Row(u.getId(), u.getName(), u.getEmail(), pretty, link, u.getCreatedAt(), u.getVerificationClaimedAt());
    }
}
