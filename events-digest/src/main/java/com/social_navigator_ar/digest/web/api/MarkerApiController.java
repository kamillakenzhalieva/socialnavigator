package com.social_navigator_ar.digest.web.api;

import com.social_navigator_ar.digest.integration.MarkerDirectory;
import com.social_navigator_ar.digest.integration.MarkerInfo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Поиск точек на карте для выбора площадки мероприятия.
 */
@RestController
@RequestMapping("/api/digest/markers")
public class MarkerApiController {

    private final MarkerDirectory markerDirectory;

    public MarkerApiController(MarkerDirectory markerDirectory) {
        this.markerDirectory = markerDirectory;
    }

    @GetMapping
    public List<MarkerInfo> search(@RequestParam(required = false) String q,
                                   @RequestParam(defaultValue = "20") int limit) {
        return markerDirectory.findPublished(q, Math.min(Math.max(limit, 1), 50));
    }
}
