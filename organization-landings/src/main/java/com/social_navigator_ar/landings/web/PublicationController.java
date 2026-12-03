package com.social_navigator_ar.landings.web;

import com.social_navigator_ar.landings.auth.LandingPrincipal;
import com.social_navigator_ar.landings.landing.OwnerAccessService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DuplicateKeyException;
import java.util.*;

@RestController
@RequestMapping("/landings/api/my/landing")
public class PublicationController {
    private final JdbcTemplate db;
    private final OwnerAccessService access;
    public PublicationController(JdbcTemplate db, OwnerAccessService access) { this.db=db; this.access=access; }
    public record PublishRequest(String slug, long version) {}
    private String slug(String s) {
        if (s == null || s.length() > 120 || !s.matches("[a-z0-9]+(?:-[a-z0-9]+)*"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Адрес должен содержать латинские буквы, цифры и дефисы");
        return s;
    }
    @GetMapping("/slug-availability")
    public Map<String,Object> available(@RequestParam String slug, @AuthenticationPrincipal LandingPrincipal principal) {
        long owner=access.requireProvider(principal.identity()); slug=slug(slug);
        Integer used=db.queryForObject("SELECT count(*) FROM landings.landing WHERE slug=? AND provider_id<>?",Integer.class,slug,owner);
        return Map.of("slug",slug,"available",used != null && used==0);
    }
    @PostMapping("/publish") @Transactional
    public Map<String,Object> publish(@RequestBody PublishRequest request,@AuthenticationPrincipal LandingPrincipal principal) {
        long owner=access.requireVerifiedProvider(principal.identity()); String slug=slug(request.slug());
        var rows=db.queryForList("SELECT l.id,l.slug,d.version,d.document::text AS document FROM landings.landing l JOIN landings.landing_draft d ON d.landing_id=l.id WHERE l.provider_id=? FOR UPDATE OF l,d",owner);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Черновик не найден");
        var row=rows.get(0); UUID landing=(UUID)row.get("id");
        if(row.get("slug")!=null && !slug.equals(row.get("slug"))) throw new ResponseStatusException(HttpStatus.CONFLICT,"Изменение опубликованного адреса недоступно");
        if(((Number)row.get("version")).longValue()!=request.version()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Сохраните актуальный черновик");
        UUID revision=UUID.randomUUID();
        Integer number=db.queryForObject("SELECT coalesce(max(revision_number),0)+1 FROM landings.landing_revision WHERE landing_id=?",Integer.class,landing);
        db.update("INSERT INTO landings.landing_revision(id,landing_id,revision_number,document,published_by_user_id) VALUES (?,?,?,?::jsonb,?)",revision,landing,number,row.get("document"),principal.identity().userId());
        try { db.update("UPDATE landings.landing SET slug=?,published_revision_id=?,updated_at=now() WHERE id=?",slug,revision,landing); }
        catch(DuplicateKeyException ex) { throw new ResponseStatusException(HttpStatus.CONFLICT,"Адрес уже занят"); }
        return Map.of("slug",slug,"url","/pages/"+slug,"published",true);
    }
    @PostMapping("/unpublish") @Transactional
    public Map<String,Object> unpublish(@AuthenticationPrincipal LandingPrincipal principal) {
        long owner=access.requireProvider(principal.identity());
        if(db.update("UPDATE landings.landing SET published_revision_id=NULL,updated_at=now() WHERE provider_id=?",owner)==0)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Лендинг не найден");
        return Map.of("published",false);
    }
}
