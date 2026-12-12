package com.social_navigator_ar.admin.controller;

import com.social_navigator_ar.admin.model.Login;
import com.social_navigator_ar.admin.model.Marker;
import com.social_navigator_ar.admin.model.Review;
import com.social_navigator_ar.admin.repository.LoginRepository;
import com.social_navigator_ar.admin.repository.MarkerRepository;
import com.social_navigator_ar.admin.repository.MarkerViewLogRepository;
import com.social_navigator_ar.admin.repository.ReviewRepository;
import com.social_navigator_ar.admin.service.AdminNotificationService;
import com.social_navigator_ar.admin.service.FileStorageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final LoginRepository loginRepository;
    private final MarkerRepository markerRepository;
    private final FileStorageService fileStorageService;
    private final PasswordEncoder passwordEncoder;
    private final AdminNotificationService adminNotificationService;
    private final ReviewRepository reviewRepository;
    private final MarkerViewLogRepository markerViewLogRepository;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public AdminController(LoginRepository loginRepository,
                           MarkerRepository markerRepository,
                           FileStorageService fileStorageService,
                           PasswordEncoder passwordEncoder,
                           AdminNotificationService adminNotificationService,
                           ReviewRepository reviewRepository,
                           MarkerViewLogRepository markerViewLogRepository,
                           org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.loginRepository = loginRepository;
        this.markerRepository = markerRepository;
        this.fileStorageService = fileStorageService;
        this.passwordEncoder = passwordEncoder;
        this.adminNotificationService = adminNotificationService;
        this.reviewRepository = reviewRepository;
        this.markerViewLogRepository = markerViewLogRepository;
        this.jdbc = jdbc;
    }

    @GetMapping("/panel")
    public String adminPanel(Model model, Authentication authentication) {
        String email = authentication.getName();
        Login adminUser = loginRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Администратор не найден: " + email));

        model.addAttribute("adminUser", adminUser);
        model.addAttribute("isSuperAdmin", adminUser.isSuperAdmin());
        model.addAttribute("notifications", adminNotificationService.latest());

        // Счётчик отзывов на проверке — для бейджа в сайдбаре
        model.addAttribute("pendingReviewsCount", reviewRepository.countByStatus(Review.Status.PUBLISHED));

        return "admin-panel";
    }

    @GetMapping("/organizations")
    public String organizationsPage(Model model, Authentication authentication) {
        String email = authentication.getName();
        Login adminUser = loginRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Администратор не найден: " + email));

        List<Marker> markers = markerRepository.findAll();

        model.addAttribute("adminUser", adminUser);
        model.addAttribute("isSuperAdmin", adminUser.isSuperAdmin());
        model.addAttribute("markers", markers);
        model.addAttribute("pendingReviewsCount", reviewRepository.countByStatus(Review.Status.PUBLISHED));

        if (!model.containsAttribute("newMarker")) {
            model.addAttribute("newMarker", new Marker());
        }
        if (!model.containsAttribute("editMarker")) {
            model.addAttribute("editMarker", new Marker());
        }

        return "admin-organizations";
    }

    @PostMapping("/markers/add")
    public String addMarker(@Valid @ModelAttribute("newMarker") Marker marker,
                            BindingResult result,
                            @RequestParam("photo") MultipartFile photo,
                            RedirectAttributes redirectAttributes,
                            Authentication authentication) {

        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("org.springframework.validation.BindingResult.newMarker", result);
            redirectAttributes.addFlashAttribute("newMarker", marker);
            return "redirect:/admin/organizations";
        }

        try {
            if (!photo.isEmpty()) {
                String imageUrl = fileStorageService.storeFile(photo);
                marker.setImageUrls(java.util.List.of(imageUrl));
            }
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Ошибка при загрузке фото");
            return "redirect:/admin/organizations";
        }

        markerRepository.save(marker);

        String adminName = loginRepository.findByEmail(authentication.getName())
                .map(Login::getName)
                .orElse(authentication.getName());
        adminNotificationService.record(
                "MARKER_ADDED",
                "Добавлена новая организация «" + marker.getName() + "» администратором " + adminName
        );

        redirectAttributes.addFlashAttribute("successMessage", "Маркер успешно добавлен");
        return "redirect:/admin/organizations";
    }

    @PostMapping("/markers/update")
    public String updateMarker(@Valid @ModelAttribute("editMarker") Marker marker,
                               BindingResult result,
                               @RequestParam(name = "photo", required = false) MultipartFile photo,
                               RedirectAttributes redirectAttributes,
                               Authentication authentication) {

        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("org.springframework.validation.BindingResult.editMarker", result);
            redirectAttributes.addFlashAttribute("editMarker", marker);
            redirectAttributes.addFlashAttribute("openEditModalForId", marker.getId());
            return "redirect:/admin/organizations";
        }

        Marker existingMarker = markerRepository.findById(marker.getId())
                .orElseThrow(() -> new IllegalArgumentException("Неверный ID маркера"));

        try {
            // Как в прежней админке: новое фото ДОБАВЛЯЕТСЯ к уже загруженным (в карточке они листаются каруселью)
            java.util.List<String> images = new java.util.ArrayList<>(existingMarker.getImageUrls());
            if (photo != null && !photo.isEmpty()) {
                images.add(fileStorageService.storeFile(photo));
            }
            marker.setImageUrls(images);
            marker.setThumbnailUrls(new java.util.ArrayList<>(existingMarker.getThumbnailUrls()));
            if (images.isEmpty()) marker.setImageUrl(existingMarker.getImageUrl());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Ошибка при загрузке фото");
            return "redirect:/admin/organizations";
        }

        // Служебные поля формой не редактируются: сохраняем как были (иначе обнулятся просмотры,
        // а точка поставщика могла бы стать «свободной» или опубликованной вопреки решению модерации).
        marker.setViews(existingMarker.getViews());
        marker.setPublished(existingMarker.isPublished());
        marker.setCreatedByProvider(existingMarker.isCreatedByProvider());

        markerRepository.save(marker);

        String adminName = loginRepository.findByEmail(authentication.getName())
                .map(Login::getName)
                .orElse(authentication.getName());
        adminNotificationService.record(
                "MARKER_UPDATED",
                "Изменены данные организации «" + marker.getName() + "» администратором " + adminName
        );

        redirectAttributes.addFlashAttribute("successMessage", "Маркер успешно обновлён");
        return "redirect:/admin/organizations";
    }

    @PostMapping("/markers/delete")
    @org.springframework.transaction.annotation.Transactional
    public String deleteMarker(@RequestParam Long id, RedirectAttributes redirectAttributes, Authentication authentication) {
        Optional<Marker> markerOpt = markerRepository.findById(id);
        Integer linked = jdbc.queryForObject(
                "SELECT count(*) FROM public.provider_profiles WHERE marker_id = ?", Integer.class, id);
        if (linked != null && linked > 0) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Эта точка привязана к профилю поставщика услуг. Скройте её через «Модерацию» (отклонение заявки), а не удаляйте.");
            return "redirect:/admin/organizations";
        }
        if (markerOpt.isPresent()) {
            String markerName = markerOpt.get().getName();

            reviewRepository.deleteByMarkerId(id);
            markerViewLogRepository.deleteByMarkerId(id);
            markerRepository.deleteById(id);

            String adminName = loginRepository.findByEmail(authentication.getName())
                    .map(Login::getName)
                    .orElse(authentication.getName());
            adminNotificationService.record(
                    "MARKER_DELETED",
                    "Удалена организация «" + markerName + "» администратором " + adminName
            );

            redirectAttributes.addFlashAttribute("successMessage", "Маркер успешно удалён.");
        } else {
            redirectAttributes.addFlashAttribute("errorMessage", "Маркер с ID " + id + " не найден.");
        }
        return "redirect:/admin/organizations";
    }

    @GetMapping("/markers/api/{id}")
    @ResponseBody
    public Marker getMarkerApi(@PathVariable Long id) {
        return markerRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Неверный ID маркера: " + id));
    }

    @PostMapping("/profile/update-field")
    @ResponseBody
    public ResponseEntity<?> updateProfileField(@RequestBody Map<String, String> body, Authentication authentication) {
        String field = body.get("field");
        String value = body.get("value");

        if (value == null || value.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Поле не может быть пустым"));
        }

        Login admin = loginRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("Администратор не найден"));

        String trimmedValue = value.trim();

        if ("name".equals(field)) {
            admin.setName(trimmedValue);
            loginRepository.save(admin);
            return ResponseEntity.ok(Map.of("value", admin.getName()));
        }

        if ("email".equals(field)) {
            String newEmail = trimmedValue.toLowerCase();
            if (!newEmail.contains("@")) {
                return ResponseEntity.badRequest().body(Map.of("message", "Введите корректный email"));
            }
            if (!newEmail.equalsIgnoreCase(admin.getEmail()) && loginRepository.existsByEmail(newEmail)) {
                return ResponseEntity.badRequest().body(Map.of("message", "Этот email уже используется"));
            }
            String oldEmail = admin.getEmail();
            admin.setEmail(newEmail);
            loginRepository.save(admin);

            // Общая сессия привязана к email (PRINCIPAL_NAME): старые сессии больше не подходят,
            // администратору нужно войти заново — иначе основной сервис не узнает пользователя.
            jdbc.update("DELETE FROM public.spring_session WHERE principal_name = ?", oldEmail);

            return ResponseEntity.ok(Map.of("value", admin.getEmail(), "relogin", true));
        }

        return ResponseEntity.badRequest().body(Map.of("message", "Неизвестное поле"));
    }

    @PostMapping("/profile/change-password")
    @ResponseBody
    public ResponseEntity<?> changePassword(@RequestBody Map<String, String> body, Authentication authentication) {
        String newPassword = body.get("newPassword");
        String confirmPassword = body.get("confirmPassword");

        if (newPassword == null || newPassword.length() < 8) {
            return ResponseEntity.badRequest().body(Map.of("message", "Пароль должен содержать не менее 8 символов"));
        }
        if (!newPassword.equals(confirmPassword)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Пароли не совпадают"));
        }

        Login admin = loginRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("Администратор не найден"));

        admin.setPassword(passwordEncoder.encode(newPassword));
        loginRepository.save(admin);

        return ResponseEntity.ok(Map.of("message", "Пароль успешно изменён"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationExceptions(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = ((org.springframework.validation.FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });
        return new ResponseEntity<>(errors, HttpStatus.BAD_REQUEST);
    }
<<<<<<< Updated upstream
=======

    @PostMapping("/markers/expert-verified")
    @ResponseBody
    public java.util.Map<String, Object> toggleExpertVerified(@RequestParam Long id,
                                                              @RequestParam boolean verified) {
        Marker m = markerRepository.findById(id)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Маркер не найден"));
        m.setExpertVerified(verified);
        markerRepository.save(m);
        return java.util.Map.of("id", m.getId(), "expertVerified", m.isExpertVerified());
    }
>>>>>>> Stashed changes
}