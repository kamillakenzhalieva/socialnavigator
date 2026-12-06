package com.social_navigator_ar.demo.controller;

import com.social_navigator_ar.demo.model.Marker;
import com.social_navigator_ar.demo.model.MarkerViewLog;
import com.social_navigator_ar.demo.model.enums.VerificationStatus;
import com.social_navigator_ar.demo.repository.MarkerRepository;
import com.social_navigator_ar.demo.repository.MarkerViewLogRepository;
import com.social_navigator_ar.demo.repository.ProviderProfileRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/map-points")
public class MapPointController {

    private final MarkerRepository markerRepository;
    private final MarkerViewLogRepository markerViewLogRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final JdbcTemplate jdbc;

    public MapPointController(MarkerRepository markerRepository,
                              MarkerViewLogRepository markerViewLogRepository,
                              ProviderProfileRepository providerProfileRepository, JdbcTemplate jdbc) {
        this.markerRepository = markerRepository;
        this.markerViewLogRepository = markerViewLogRepository;
        this.providerProfileRepository = providerProfileRepository;
        this.jdbc = jdbc;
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
        dto.put("imageUrl", m.getImageUrl());
        dto.put("views", m.getViews());
        var profile = providerProfileRepository.findByMarkerId(m.getId());
        boolean verified = profile.map(p -> p.getVerificationStatus() == VerificationStatus.VERIFIED).orElse(false);
        dto.put("priorityActive", profile.map(p -> p.isPriorityActive()).orElse(false));
        dto.put("verified", verified);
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
}
