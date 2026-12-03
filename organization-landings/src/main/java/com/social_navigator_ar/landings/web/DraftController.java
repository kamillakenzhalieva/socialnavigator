package com.social_navigator_ar.landings.web;

import com.social_navigator_ar.landings.auth.LandingPrincipal;
import com.social_navigator_ar.landings.landing.DraftService;
import com.social_navigator_ar.landings.landing.DraftView;
import com.social_navigator_ar.landings.landing.SaveDraftRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/landings/api/my/landing")
public class DraftController {
    private final DraftService drafts;

    public DraftController(DraftService drafts) {
        this.drafts = drafts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DraftView create(@AuthenticationPrincipal LandingPrincipal principal) {
        return drafts.create(principal.identity());
    }

    @GetMapping("/draft")
    public DraftView load(@AuthenticationPrincipal LandingPrincipal principal) {
        return drafts.load(principal.identity());
    }

    @PutMapping("/draft")
    public DraftView save(@AuthenticationPrincipal LandingPrincipal principal,
                          @RequestBody SaveDraftRequest request) {
        return drafts.save(principal.identity(), request);
    }
}
