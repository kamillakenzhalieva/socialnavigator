package com.social_navigator_ar.demo.controller;

import com.social_navigator_ar.demo.model.Marker;
import com.social_navigator_ar.demo.model.MarkerViewLog;
import com.social_navigator_ar.demo.model.enums.VerificationStatus;
import com.social_navigator_ar.demo.repository.LoginRepository;
import com.social_navigator_ar.demo.repository.MarkerRepository;
import com.social_navigator_ar.demo.repository.MarkerViewLogRepository;
import com.social_navigator_ar.demo.repository.ProviderProfileRepository;
import com.social_navigator_ar.demo.repository.ReviewRepository;
import com.social_navigator_ar.demo.service.FileStorageService;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/map-points")
public class MapPointController {

    private final MarkerRepository markerRepository;
    private final MarkerViewLogRepository markerViewLogRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final JdbcTemplate jdbc;
    private final FileStorageService fileStorageService;
    private final ReviewRepository reviewRepository;
    private final LoginRepository loginRepository;

    public MapPointController(MarkerRepository markerRepository,
                              MarkerViewLogRepository markerViewLogRepository,
                              ProviderProfileRepository providerProfileRepository,
                              JdbcTemplate jdbc,
                              FileStorageService fileStorageService,
                              ReviewRepository reviewRepository,
                              LoginRepository loginRepository) {
        this.markerRepository = markerRepository;
        this.markerViewLogRepository = markerViewLogRepository;
        this.providerProfileRepository = providerProfileRepository;
        this.jdbc = jdbc;
        this.fileStorageService = fileStorageService;
        this.reviewRepository = reviewRepository;
        this.loginRepository = loginRepository;
    }

    // Получение только опубликованных маркеров
    @GetMapping
    public List<Map<String, Object>> getMapPoints() {
        List<Marker> markers = markerRepository.findByPublishedTrue();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Marker m : markers) {
            result.add(toDto(m));
        }
        return result;
    }

    private Map<String, Object> toDto(Marker m) {
        Map<String, Object> dto = new HashMap<>();
        dto.put("id", m.getId());
        dto.put("name", m.getName());
        dto.put("address", m.getAddress());
        dto.put("latitude", m.getLatitude());
        dto.put("longitude", m.getLongitude());
        dto.put("diagnosis", m.getDiagnosis());
        dto.put("age", m.getAge());
        dto.put("phone", m.getPhone());
        dto.put("email", m.getEmail());
        dto.put("imageUrl", normalizeUploadUrl(m.getImageUrl()));
        // Для карусели фото на карточке: все фото; если их нет — одиночное imageUrl (профили поставщиков)
        java.util.List<String> photos = new java.util.ArrayList<>();
        for (String u : m.getImageUrls()) {
            String n = normalizeUploadUrl(u);
            if (n != null) photos.add(n);
        }
        if (photos.isEmpty()) {
            String single = normalizeUploadUrl(m.getImageUrl());
            if (single != null) photos.add(single);
        }
        dto.put("imageUrls", photos);
        java.util.List<String> thumbs = new java.util.ArrayList<>();
        for (String u : m.getThumbnailUrls()) {
            String n = normalizeUploadUrl(u);
            if (n != null) thumbs.add(n);
        }
<<<<<<< Updated upstream
        dto.put("thumbnailUrls", thumbs);
        dto.put("views", m.getViews());
        boolean verified = providerProfileRepository.findByMarkerId(m.getId())
=======
        // Если превью нет или их меньше, чем фото — в карусели показываем полные фото
        if (thumbs.isEmpty() || thumbs.size() < photos.size()) {
            thumbs = new java.util.ArrayList<>(photos);
        }
        dto.put("thumbnailUrls", thumbs);
        dto.put("views", m.getViews());
        var profile = providerProfileRepository.findByMarkerId(m.getId());
        boolean verified = profile
>>>>>>> Stashed changes
                .map(p -> p.getVerificationStatus() == VerificationStatus.VERIFIED)
                .orElse(false);
        dto.put("verified", verified);
        dto.put("priorityActive", profile.map(p -> p.isPriorityActive()).orElse(false));
        dto.put("expertVerified", m.isExpertVerified());
        if (verified) {
            try {
                var slugs = jdbc.queryForList("SELECT l.slug FROM landings.landing l JOIN public.provider_profiles p ON p.id=l.provider_id WHERE p.marker_id=? AND p.verification_status='VERIFIED' AND l.published_revision_id IS NOT NULL AND l.slug IS NOT NULL", String.class, m.getId());
                if (!slugs.isEmpty()) dto.put("landingUrl", "/pages/" + slugs.get(0));
            } catch (DataAccessException ignored) {
                // The map stays available when the optional landings schema is absent.
            }
        }
        return dto;
    }


    // ---- Inline-редактирование карты (только ADMIN) ----

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> createMarker(
            @RequestParam String name,
            @RequestParam(required = false) String address,
            @RequestParam Double latitude,
            @RequestParam Double longitude,
            @RequestParam(required = false) String diagnosis,
            @RequestParam(required = false) String age,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String email,
            @RequestParam(value = "photos", required = false) List<MultipartFile> photos,
            @RequestParam(value = "thumbnails", required = false) List<MultipartFile> thumbnails,
            Authentication authentication
    ) {
        Marker marker = new Marker();
        marker.setName(name);
        marker.setAddress(address);
        marker.setLatitude(latitude);
        marker.setLongitude(longitude);
        marker.setDiagnosis(diagnosis);
        marker.setAge(age);
        marker.setPhone(phone);
        marker.setEmail(email);
        marker.setPublished(true);
        marker.setCreatedByProvider(false);

        List<String> urls = new ArrayList<>();
        List<String> thumbUrls = new ArrayList<>();
        try {
            if (photos != null) {
                for (int i = 0; i < photos.size(); i++) {
                    MultipartFile photo = photos.get(i);
                    if (photo != null && !photo.isEmpty()) {
                        String fullUrl = fileStorageService.storeFile(photo);
                        urls.add(fullUrl);
                        MultipartFile thumb = (thumbnails != null && i < thumbnails.size()) ? thumbnails.get(i) : null;
                        thumbUrls.add((thumb != null && !thumb.isEmpty()) ? fileStorageService.storeFile(thumb) : fullUrl);
                    }
                }
            }
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("message", "Ошибка при загрузке фото"));
        }
        marker.setImageUrls(urls);
        marker.setThumbnailUrls(thumbUrls);

        Marker saved = markerRepository.save(marker);
        return ResponseEntity.ok(toDto(saved));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateMarker(
            @PathVariable Long id,
            @RequestParam String name,
            @RequestParam(required = false) String address,
            @RequestParam Double latitude,
            @RequestParam Double longitude,
            @RequestParam(required = false) String diagnosis,
            @RequestParam(required = false) String age,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String email,
            @RequestParam(value = "existingImages", required = false) List<String> existingImages,
            @RequestParam(value = "existingThumbnails", required = false) List<String> existingThumbnails,
            @RequestParam(value = "photos", required = false) List<MultipartFile> photos,
            @RequestParam(value = "thumbnails", required = false) List<MultipartFile> thumbnails,
            Authentication authentication
    ) {
        Optional<Marker> opt = markerRepository.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Marker marker = opt.get();
        marker.setName(name);
        marker.setAddress(address);
        marker.setLatitude(latitude);
        marker.setLongitude(longitude);
        marker.setDiagnosis(diagnosis);
        marker.setAge(age);
        marker.setPhone(phone);
        marker.setEmail(email);

        List<String> urls = new ArrayList<>();
        List<String> thumbUrls = new ArrayList<>();
        if (existingImages != null) {
            for (int i = 0; i < existingImages.size(); i++) {
                String u = existingImages.get(i);
                if (u != null && !u.isBlank()) {
                    urls.add(u);
                    String th = (existingThumbnails != null && i < existingThumbnails.size()) ? existingThumbnails.get(i) : u;
                    thumbUrls.add(th != null ? th : u);
                }
            }
        }
        try {
            if (photos != null) {
                for (int i = 0; i < photos.size(); i++) {
                    MultipartFile photo = photos.get(i);
                    if (photo != null && !photo.isEmpty()) {
                        String fullUrl = fileStorageService.storeFile(photo);
                        urls.add(fullUrl);
                        MultipartFile thumb = (thumbnails != null && i < thumbnails.size()) ? thumbnails.get(i) : null;
                        thumbUrls.add((thumb != null && !thumb.isEmpty()) ? fileStorageService.storeFile(thumb) : fullUrl);
                    }
                }
            }
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("message", "Ошибка при загрузке фото"));
        }
        marker.setImageUrls(urls);
        marker.setThumbnailUrls(thumbUrls);
        if (urls.isEmpty()) {
            marker.setImageUrl(null);
        }

        Marker saved = markerRepository.save(marker);
        return ResponseEntity.ok(toDto(saved));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<?> deleteMarker(@PathVariable Long id, Authentication authentication) {
        Optional<Marker> optionalMarker = markerRepository.findById(id);
        if (optionalMarker.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        reviewRepository.deleteByMarkerId(id);
        markerViewLogRepository.deleteByMarkerId(id);
        // Снимаем связь с анкетами поставщиков, если есть
        try {
            jdbc.update("UPDATE public.provider_profiles SET marker_id = NULL WHERE marker_id = ?", id);
        } catch (DataAccessException ignored) { }
        markerRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("deleted", true));
    }


    // Увеличение количества просмотров
    @PostMapping("/{id}/increment-view")
    public ResponseEntity<Marker> incrementView(@PathVariable Long id) {
        Optional<Marker> optionalMarker = markerRepository.findById(id);
        if (optionalMarker.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Marker marker = optionalMarker.get();
        marker.setViews(marker.getViews() + 1);
        markerRepository.save(marker);

        MarkerViewLog log = new MarkerViewLog(marker);
        markerViewLogRepository.save(log); // Используем экземпляр репозитория

        return ResponseEntity.ok(marker);
    }

    @GetMapping("/{id}/view-stats")
    public ResponseEntity<List<Map<String, Object>>> getViewStats(@PathVariable Long id) {
        List<Object[]> stats = markerViewLogRepository.countViewsByDate(id); // Используем экземпляр репозитория
        List<Map<String, Object>> result = new ArrayList<>();

        for (Object[] row : stats) {
            Map<String, Object> map = new HashMap<>();
            map.put("date", row[0]);
            map.put("count", row[1]);
            result.add(map);
        }

        return ResponseEntity.ok(result);
    }

    /** Приводит путь фото к URL, доступному с фронта (/uploads/...). */
    private static String normalizeUploadUrl(String url) {
        if (url == null || url.isBlank()) return null;
        String u = url.trim().replace('\\', '/');
        if (u.startsWith("http://") || u.startsWith("https://") || u.startsWith("/")) return u;
        if (u.startsWith("uploads/")) return "/" + u;
        if (u.contains("uploads/")) {
            int i = u.indexOf("uploads/");
            return "/" + u.substring(i);
        }
        int slash = u.lastIndexOf('/');
        String name = slash >= 0 ? u.substring(slash + 1) : u;
        return "/uploads/" + name;
    }

}
