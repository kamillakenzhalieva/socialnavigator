package com.social_navigator_ar.landings.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.social_navigator_ar.landings.media.MediaStorage;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
public class PublicPageController {
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    private final MediaStorage storage;
    public PublicPageController(JdbcTemplate db, ObjectMapper mapper, MediaStorage storage) { this.db=db; this.mapper=mapper; this.storage=storage; }
    private ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND,"Страница не найдена"); }
    private JsonNode document(String slug) {
        var rows=db.queryForList("SELECT r.document::text FROM landings.landing l JOIN landings.landing_revision r ON r.id=l.published_revision_id JOIN public.provider_profiles p ON p.id=l.provider_id WHERE l.slug=? AND p.verification_status='VERIFIED'",String.class,slug);
        if(rows.isEmpty()) throw missing();
        try { return mapper.readTree(rows.get(0)); } catch (Exception ex) { throw missing(); }
    }
    private boolean referenced(JsonNode node, String id) {
        if (node.isObject()) {
            var fields=node.fields();
            while(fields.hasNext()) { var entry=fields.next(); if((entry.getKey().endsWith("MediaId") || entry.getKey().equals("mediaId")) && id.equals(entry.getValue().asText())) return true; if(referenced(entry.getValue(),id)) return true; }
        } else if (node.isArray()) for(JsonNode child:node) if(referenced(child,id)) return true;
        return false;
    }
    @GetMapping("/pages/{slug}/media/{id}")
    public ResponseEntity<byte[]> media(@PathVariable String slug,@PathVariable UUID id) {
        JsonNode doc=document(slug);
        if(!referenced(doc,id.toString())) throw missing();
        var rows=db.queryForList("SELECT a.storage_key,a.mime_type FROM landings.media_asset a JOIN landings.landing l ON l.provider_id=a.provider_id WHERE l.slug=? AND a.id=? AND a.status='READY'",slug,id);
        if(rows.isEmpty()) throw missing();
        try { var row=rows.get(0); return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.parseMediaType((String)row.get("mime_type"))).header("X-Content-Type-Options","nosniff").body(storage.read((String)row.get("storage_key"))); }
        catch(Exception ex) { throw missing(); }
    }
    @GetMapping(value="/pages/{slug}", produces="text/html;charset=UTF-8")
    public ResponseEntity<String> page(@PathVariable String slug) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(LandingPageRenderer.render(document(slug), id -> "/pages/" + slug + "/media/" + id));
    }

    // Uses the same PROVIDER and CSRF rules as the other editor endpoints.
    @PostMapping("/landings/api/my/landing/preview")
    public Map<String, String> preview(@RequestBody JsonNode document) {
        return Map.of("html", LandingPageRenderer.render(document, id -> "/landings/api/my/media/" + id + "/file"));
    }
}
