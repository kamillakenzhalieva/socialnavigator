package com.social_navigator_ar.demo.controller;

import com.social_navigator_ar.demo.model.*;
import com.social_navigator_ar.demo.model.enums.VerificationStatus;
import com.social_navigator_ar.demo.repository.*;
import com.social_navigator_ar.demo.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.*;

@RestController
@RequestMapping("/api/admin/verifications")
@PreAuthorize("hasRole('ADMIN')")
@Transactional(readOnly = true)
public class VerificationApiController {
    private final ProviderProfileRepository profiles;
    private final ProviderDocumentRepository documents;
    private final LoginRepository users;
    private final ProviderProfileService decisions;
    private final DocumentStorageService storage;

    public VerificationApiController(ProviderProfileRepository profiles, ProviderDocumentRepository documents,
            LoginRepository users, ProviderProfileService decisions, DocumentStorageService storage) {
        this.profiles = profiles; this.documents = documents; this.users = users;
        this.decisions = decisions; this.storage = storage;
    }

    @GetMapping("/csrf")
    public Map<String,String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @GetMapping
    public Map<String,Object> list(@RequestParam(required = false) VerificationStatus status) {
        var found = status == null ? profiles.findAll() : profiles.findByVerificationStatusOrderBySubmittedAtAsc(status);
        return Map.of("items", found.stream().map(p -> card(p, false)).toList(), "total", found.size());
    }

    @GetMapping("/{profileId}")
    public Map<String,Object> detail(@PathVariable Long profileId) { return card(profile(profileId), true); }

    @PostMapping("/{profileId}/approve")
    @Transactional
    public Map<String,Object> approve(@PathVariable Long profileId, Authentication authentication) {
        var p = profile(profileId);
        decisions.approve(p, admin(authentication));
        return card(p, true);
    }

    public record Rejection(@NotBlank @Size(max = 1000) String reason) {}

    @PostMapping("/{profileId}/reject")
    @Transactional
    public Map<String,Object> reject(@PathVariable Long profileId, @Valid @RequestBody Rejection body,
                                     Authentication authentication) {
        var p = profile(profileId);
        decisions.reject(p, admin(authentication), body.reason());
        return card(p, true);
    }

    @GetMapping("/documents/{docId}/file")
    public ResponseEntity<Resource> file(@PathVariable Long docId) {
        var doc = documents.findById(docId).orElseThrow(() -> missing("Документ не найден"));
        try {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                            .filename(doc.getOriginalFilename() == null ? "document" : doc.getOriginalFilename(), StandardCharsets.UTF_8).build().toString())
                    .body(storage.loadAsResource(doc.getStoredFilename()));
        } catch (IOException ex) { throw missing("Файл документа не найден"); }
    }

    private ProviderProfile profile(Long id) { return profiles.findById(id).orElseThrow(() -> missing("Профиль не найден")); }
    private Login admin(Authentication auth) { return users.findByEmail(auth.getName()).orElseThrow(() -> missing("Администратор не найден")); }
    private ResponseStatusException missing(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }

    private Map<String,Object> card(ProviderProfile p, boolean full) {
        Map<String,Object> dto = new LinkedHashMap<>();
        dto.put("profileId", p.getId()); dto.put("userId", p.getUser().getId());
        dto.put("userName", p.getUser().getName()); dto.put("userEmail", p.getUser().getEmail());
        dto.put("type", p.getType()); dto.put("verificationStatus", p.getVerificationStatus());
        dto.put("displayName", p.getDisplayName()); dto.put("submittedAt", p.getSubmittedAt());
        dto.put("verifiedAt", p.getVerifiedAt()); dto.put("verifiedBy", p.getVerifiedBy() == null ? null : p.getVerifiedBy().getId());
        dto.put("rejectReason", p.getRejectReason()); dto.put("updatedAt", p.getUpdatedAt());
        var docs = documents.findByProfileIdOrderByUploadedAtDesc(p.getId());
        dto.put("documentCount", docs.size());
        if (full) {
            dto.put("contactPhone", p.getContactPhone()); dto.put("contactEmail", p.getContactEmail());
            dto.put("website", p.getWebsite()); dto.put("description", p.getDescription());
            dto.put("legalName", p.getLegalName()); dto.put("inn", p.getInn()); dto.put("ogrn", p.getOgrn());
            dto.put("legalAddress", p.getLegalAddress()); dto.put("contactPerson", p.getContactPerson());
            dto.put("fullName", p.getFullName()); dto.put("profession", p.getProfession());
            dto.put("specialization", p.getSpecialization()); dto.put("experienceYears", p.getExperienceYears());
            dto.put("education", p.getEducation()); dto.put("createdAt", p.getCreatedAt());
            dto.put("marker", p.getMarker());
            dto.put("documents", docs.stream().map(this::document).toList());
        }
        return dto;
    }

    private Map<String,Object> document(ProviderDocument d) {
        Map<String,Object> dto = new LinkedHashMap<>();
        dto.put("id", d.getId()); dto.put("profileId", d.getProfile().getId()); dto.put("docType", d.getDocType());
        dto.put("title", d.getTitle()); dto.put("originalFilename", d.getOriginalFilename());
        dto.put("contentType", d.getContentType()); dto.put("sizeBytes", d.getSizeBytes());
        dto.put("uploadedAt", d.getUploadedAt());
        dto.put("downloadUrl", "/api/admin/verifications/documents/" + d.getId() + "/file");
        return dto;
    }
}
