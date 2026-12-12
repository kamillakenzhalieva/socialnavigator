package com.social_navigator_ar.demo.controller;

import com.social_navigator_ar.demo.model.Login;
import com.social_navigator_ar.demo.model.Marker;
import com.social_navigator_ar.demo.model.ProviderDocument;
import com.social_navigator_ar.demo.model.ProviderProfile;
import com.social_navigator_ar.demo.model.enums.AccountType;
import com.social_navigator_ar.demo.model.enums.DocumentType;
import com.social_navigator_ar.demo.model.enums.ProviderType;
import com.social_navigator_ar.demo.model.enums.VerificationStatus;
import com.social_navigator_ar.demo.repository.LoginRepository;
import com.social_navigator_ar.demo.repository.MarkerRepository;
import com.social_navigator_ar.demo.repository.ProviderDocumentRepository;
import com.social_navigator_ar.demo.repository.ProviderProfileRepository;
import com.social_navigator_ar.demo.service.DocumentStorageService;
import com.social_navigator_ar.demo.service.ProviderProfileService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Единый личный кабинет для организации и частного специалиста.
 * Один шаблон cabinet-provider, блоки профиля зависят от типа аккаунта.
 */
@Controller
@RequestMapping("/cabinet/provider")
public class CabinetProviderController {

    // Границы Астраханской области (прямоугольник) для привязки маркера
    private static final double MIN_LAT = 45.5, MAX_LAT = 48.3;
    private static final double MIN_LON = 45.5, MAX_LON = 49.2;

    private final LoginRepository loginRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final ProviderDocumentRepository providerDocumentRepository;
    private final MarkerRepository markerRepository;
    private final ProviderProfileService providerProfileService;
    private final DocumentStorageService documentStorageService;

    @Value("${documents.max-per-profile:10}")
    private int maxDocumentsPerProfile;

    public CabinetProviderController(LoginRepository loginRepository,
                                     ProviderProfileRepository providerProfileRepository,
                                     ProviderDocumentRepository providerDocumentRepository,
                                     MarkerRepository markerRepository,
                                     ProviderProfileService providerProfileService,
                                     DocumentStorageService documentStorageService) {
        this.loginRepository = loginRepository;
        this.providerProfileRepository = providerProfileRepository;
        this.providerDocumentRepository = providerDocumentRepository;
        this.markerRepository = markerRepository;
        this.providerProfileService = providerProfileService;
        this.documentStorageService = documentStorageService;
    }

    /**
     * Единый личный кабинет поставщика услуг. Организация и частный специалист
     * видят один и тот же набор полей; тип — это переключатель внутри профиля.
     */
    @GetMapping
    public String cabinet(Authentication authentication, Model model) {
        Login user = currentUser(authentication);
        ProviderProfile profile = providerProfileService.getOrCreate(user);

        model.addAttribute("user", user);
        model.addAttribute("profile", profile);
        model.addAttribute("documents", providerDocumentRepository.findByProfileIdOrderByUploadedAtDesc(profile.getId()));
        model.addAttribute("documentTypes", DocumentType.values());
        model.addAttribute("providerTypes", ProviderType.values());
        model.addAttribute("accountType", user.getAccountType());
        model.addAttribute("marker", profile.getMarker());
        model.addAttribute("freeMarkers", markerRepository.findFreeMarkers());
        model.addAttribute("priorityUntilDisplay", profile.getPriorityUntil() == null ? null :
                java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")
                        .withZone(java.time.ZoneId.of("Europe/Astrakhan"))
                        .format(profile.getPriorityUntil()));
        model.addAttribute("priorityActive", profile.isPriorityActive());
        return "cabinet-provider";
    }

    @PostMapping
    public String updateProfile(Authentication authentication,
                                @RequestParam(required = false) String type,
                                @RequestParam String displayName,
                                @RequestParam(required = false) String contactPhone,
                                @RequestParam(required = false) String contactEmail,
                                @RequestParam(required = false) String website,
                                @RequestParam(required = false) String description,
                                @RequestParam(required = false) String legalName,
                                @RequestParam(required = false) String inn,
                                @RequestParam(required = false) String ogrn,
                                @RequestParam(required = false) String legalAddress,
                                @RequestParam(required = false) String contactPerson,
                                @RequestParam(required = false) String fullName,
                                @RequestParam(required = false) String profession,
                                @RequestParam(required = false) String specialization,
                                @RequestParam(required = false) Integer experienceYears,
                                @RequestParam(required = false) String education,
                                RedirectAttributes ra) {
        Login user = currentUser(authentication);
        ProviderProfile profile = providerProfileService.getOrCreate(user);

        if (displayName == null || displayName.trim().isEmpty()) {
            ra.addFlashAttribute("errorMessage", "Название/имя профиля не может быть пустым.");
            return "redirect:/cabinet/provider";
        }

        boolean wasVerified = profile.getVerificationStatus() == VerificationStatus.VERIFIED;
        String signatureBefore = signature(profile);

        // Тип — переключатель внутри профиля (влияет только на обязательность документов)
        ProviderType newType = parseProviderType(type);
        if (newType != null && newType != profile.getType()) {
            profile.setType(newType);
            user.setAccountType(newType == ProviderType.ORGANIZATION
                    ? AccountType.ORGANIZATION : AccountType.SPECIALIST);
            loginRepository.save(user);
        }

        // Единый набор полей для обоих типов, без ветвлений
        profile.setDisplayName(displayName.trim());
        profile.setContactPhone(trim(contactPhone));
        profile.setContactEmail(trim(contactEmail));
        profile.setWebsite(trim(website));
        profile.setDescription(trim(description));
        profile.setLegalName(trim(legalName));
        profile.setInn(trim(inn));
        profile.setOgrn(trim(ogrn));
        profile.setLegalAddress(trim(legalAddress));
        profile.setContactPerson(trim(contactPerson));
        profile.setFullName(trim(fullName));
        profile.setProfession(trim(profession));
        profile.setSpecialization(trim(specialization));
        profile.setExperienceYears(experienceYears);
        profile.setEducation(trim(education));

        providerProfileRepository.save(profile);

        // Правка ТОЛЬКО контактов (телефон/email/сайт) не сбрасывает верификацию.
        // Изменение реквизитов/названия/типа — возвращает в «на проверке».
        if (!signatureBefore.equals(signature(profile))) {
            providerProfileService.markPendingAfterEdit(profile);
            ra.addFlashAttribute("successMessage", wasVerified
                    ? "Профиль сохранён и отправлен на повторную проверку."
                    : "Профиль сохранён.");
        } else {
            ra.addFlashAttribute("successMessage", "Профиль сохранён.");
        }
        return "redirect:/cabinet/provider";
    }

    // === Загрузка подтверждающих документов (специалист и организация) ===
    @PostMapping("/documents")
    public String uploadDocument(Authentication authentication,
                                 @RequestParam("file") MultipartFile file,
                                 @RequestParam(required = false) String docType,
                                 @RequestParam(required = false) String title,
                                 RedirectAttributes ra) {
        Login user = currentUser(authentication);
        ProviderProfile profile = providerProfileService.getOrCreate(user);

        if (providerDocumentRepository.countByProfileId(profile.getId()) >= maxDocumentsPerProfile) {
            ra.addFlashAttribute("errorMessage",
                    "Достигнут лимит документов (" + maxDocumentsPerProfile + "). Удалите ненужные перед загрузкой.");
            return "redirect:/cabinet/provider";
        }

        try {
            String stored = documentStorageService.store(file, profile.getId());
            ProviderDocument doc = new ProviderDocument();
            doc.setProfile(profile);
            doc.setDocType(parseDocType(docType));
            doc.setTitle(trim(title));
            doc.setOriginalFilename(file.getOriginalFilename());
            doc.setStoredFilename(stored);
            doc.setContentType(file.getContentType());
            doc.setSizeBytes(file.getSize());
            providerDocumentRepository.save(doc);

            providerProfileService.markPendingAfterEdit(profile);
            ra.addFlashAttribute("successMessage", "Документ загружен.");
        } catch (IllegalArgumentException | java.io.IOException e) {
            ra.addFlashAttribute("errorMessage", "Ошибка загрузки: " + e.getMessage());
        }
        return "redirect:/cabinet/provider";
    }

    @PostMapping("/documents/{id}/delete")
    public String deleteDocument(Authentication authentication,
                                 @PathVariable Long id,
                                 RedirectAttributes ra) {
        Login user = currentUser(authentication);
        ProviderProfile profile = providerProfileService.getOrCreate(user);
        ProviderDocument doc = providerDocumentRepository.findById(id).orElse(null);

        if (doc == null || !doc.getProfile().getId().equals(profile.getId())) {
            ra.addFlashAttribute("errorMessage", "Документ не найден.");
            return "redirect:/cabinet/provider";
        }

        documentStorageService.delete(doc.getStoredFilename());
        providerDocumentRepository.delete(doc);
        providerProfileService.markPendingAfterEdit(profile);
        ra.addFlashAttribute("successMessage", "Документ удалён.");
        return "redirect:/cabinet/provider";
    }

    // Владелец скачивает свой документ
    @GetMapping("/documents/{id}/file")
    public ResponseEntity<Resource> downloadDocument(Authentication authentication, @PathVariable Long id) {
        Login user = currentUser(authentication);
        ProviderProfile profile = providerProfileService.getOrCreate(user);
        ProviderDocument doc = providerDocumentRepository.findById(id).orElse(null);

        if (doc == null || !doc.getProfile().getId().equals(profile.getId())) {
            return ResponseEntity.notFound().build();
        }
        return buildFileResponse(doc);
    }

    // === Отправка профиля на проверку ===
    @PostMapping("/submit")
    public String submit(Authentication authentication, RedirectAttributes ra) {
        Login user = currentUser(authentication);
        ProviderProfile profile = providerProfileService.getOrCreate(user);

        if (profile.getDisplayName() == null || profile.getDisplayName().trim().isEmpty()) {
            ra.addFlashAttribute("errorMessage", "Заполните название/имя профиля перед отправкой.");
            return "redirect:/cabinet/provider";
        }
        if (profile.getType() == ProviderType.SPECIALIST
                && providerDocumentRepository.countByProfileId(profile.getId()) == 0) {
            ra.addFlashAttribute("errorMessage", "Для частного специалиста требуется загрузить хотя бы один документ.");
            return "redirect:/cabinet/provider";
        }
        if (profile.getMarker() == null) {
            ra.addFlashAttribute("errorMessage", "Укажите точку на карте перед отправкой.");
            return "redirect:/cabinet/provider";
        }

        providerProfileService.submitForVerification(profile);
        ra.addFlashAttribute("successMessage", "Профиль отправлен на проверку.");
        return "redirect:/cabinet/provider";
    }

    // === Точка на карте (одинаково для организации и специалиста) ===
    @PostMapping("/marker")
    public String saveMarker(Authentication authentication,
                             @RequestParam(required = false) Long existingMarkerId,
                             @RequestParam(required = false) Double latitude,
                             @RequestParam(required = false) Double longitude,
                             @RequestParam(required = false) String address,
                             @RequestParam(required = false) String pointName,
                             RedirectAttributes ra) {
        Login user = currentUser(authentication);
        ProviderProfile profile = providerProfileService.getOrCreate(user);

        Marker marker;
        if (existingMarkerId != null) {
            // Привязка к существующей свободной точке (созданной администратором)
            marker = markerRepository.findById(existingMarkerId).orElse(null);
            if (marker == null) {
                ra.addFlashAttribute("errorMessage", "Выбранная точка не найдена.");
                return "redirect:/cabinet/provider";
            }
            boolean takenByAnother = providerProfileRepository.findByMarkerId(existingMarkerId)
                    .filter(p -> !p.getId().equals(profile.getId()))
                    .isPresent();
            if (takenByAnother) {
                ra.addFlashAttribute("errorMessage", "Эта точка уже привязана к другому профилю.");
                return "redirect:/cabinet/provider";
            }
            // Свободную точку не переименовываем и не переносим — только привязываем
        } else {
            // Новая точка по клику на карте или геокодированному адресу
            if (latitude == null || longitude == null) {
                ra.addFlashAttribute("errorMessage", "Выберите точку на карте или укажите адрес.");
                return "redirect:/cabinet/provider";
            }
            if (latitude < MIN_LAT || latitude > MAX_LAT || longitude < MIN_LON || longitude > MAX_LON) {
                ra.addFlashAttribute("errorMessage", "Точка должна находиться в пределах Астраханской области.");
                return "redirect:/cabinet/provider";
            }
            marker = profile.getMarker();
            if (marker == null) {
                marker = new Marker();
                marker.setCreatedByProvider(true);
            }
            marker.setName(pointName != null && !pointName.trim().isEmpty()
                    ? pointName.trim()
                    : profile.getDisplayName());
            marker.setAddress(trim(address));
            marker.setLatitude(latitude);
            marker.setLongitude(longitude);
        }

        marker.setEmail(profile.getContactEmail());
        marker.setPhone(profile.getContactPhone());
        // До верификации точка скрыта с публичной карты
        marker.setPublished(false);
        markerRepository.save(marker);

        profile.setMarker(marker);
        providerProfileRepository.save(profile);
        providerProfileService.markPendingAfterEdit(profile);

        ra.addFlashAttribute("successMessage", "Точка сохранена. Она появится на карте после верификации.");
        return "redirect:/cabinet/provider";
    }

    // === Вспомогательные методы ===

    private Login currentUser(Authentication authentication) {
        return loginRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("Пользователь не найден: " + authentication.getName()));
    }

    private DocumentType parseDocType(String value) {
        if (value == null || value.isBlank()) {
            return DocumentType.OTHER;
        }
        try {
            return DocumentType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return DocumentType.OTHER;
        }
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private ProviderType parseProviderType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return ProviderType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // Подпись «значимых» полей: изменение любого из них возвращает профиль на проверку.
    // Контакты (телефон, email, сайт) сюда НЕ входят — их правка верификацию не сбрасывает.
    private String signature(ProviderProfile p) {
        return String.join("|",
                String.valueOf(p.getType()),
                nz(p.getDisplayName()),
                nz(p.getDescription()),
                nz(p.getLegalName()),
                nz(p.getInn()),
                nz(p.getOgrn()),
                nz(p.getLegalAddress()),
                nz(p.getContactPerson()),
                nz(p.getFullName()),
                nz(p.getProfession()),
                nz(p.getSpecialization()),
                p.getExperienceYears() == null ? "" : p.getExperienceYears().toString(),
                nz(p.getEducation()));
    }

    private String nz(String value) {
        return value == null ? "" : value;
    }

    private ResponseEntity<Resource> buildFileResponse(ProviderDocument doc) {
        try {
            Resource resource = documentStorageService.loadAsResource(doc.getStoredFilename());
            String filename = doc.getOriginalFilename() != null ? doc.getOriginalFilename() : "document";
            String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
            MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
            if (doc.getContentType() != null) {
                try {
                    mediaType = MediaType.parseMediaType(doc.getContentType());
                } catch (Exception ignored) {
                }
            }
            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + encoded + "\"; filename*=UTF-8''" + encoded)
                    .body(resource);
        } catch (java.io.IOException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/priority")
    public String activatePriority(Authentication authentication,
                                   @RequestParam int days,
                                   org.springframework.web.servlet.mvc.support.RedirectAttributes ra) {
        var profile = providerProfileService.getOrCreate(currentUser(authentication));
        if ((days != 7 && days != 14 && days != 30)
                || profile.getMarker() == null
                || !profile.getMarker().isPublished()
                || profile.getVerificationStatus() != VerificationStatus.VERIFIED) {
            ra.addFlashAttribute("errorMessage",
                    "Приоритет доступен для опубликованной точки подтверждённого профиля; выберите срок 7, 14 или 30 дней.");
        } else {
            java.time.Instant now = java.time.Instant.now();
            java.time.Instant start = profile.getPriorityUntil() != null && profile.getPriorityUntil().isAfter(now)
                    ? profile.getPriorityUntil() : now;
            profile.setPriorityUntil(start.plus(java.time.Duration.ofDays(days)));
            providerProfileRepository.save(profile);
            ra.addFlashAttribute("successMessage", "Демо-оплата подтверждена. Приоритетное размещение активировано.");
        }
        return "redirect:/cabinet/provider";
    }
}
