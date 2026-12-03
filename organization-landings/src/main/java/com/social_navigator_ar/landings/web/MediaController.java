package com.social_navigator_ar.landings.web;

import com.social_navigator_ar.landings.auth.LandingPrincipal;
import com.social_navigator_ar.landings.media.MediaService;
import com.social_navigator_ar.landings.media.MediaView;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/landings/api/my/media")
public class MediaController {
    private final MediaService media;

    public MediaController(MediaService media) {
        this.media = media;
    }

    @GetMapping
    public List<MediaView> list(@AuthenticationPrincipal LandingPrincipal principal) {
        return media.list(principal.identity());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public MediaView upload(@AuthenticationPrincipal LandingPrincipal principal,
                            @RequestParam("file") MultipartFile file) {
        return media.upload(principal.identity(), file);
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> file(@AuthenticationPrincipal LandingPrincipal principal,
                                       @PathVariable UUID id) {
        MediaService.StoredMedia stored = media.ownedFile(principal.identity(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.mimeType()))
                .cacheControl(CacheControl.noStore())
                .body(media.read(stored));
    }
}
