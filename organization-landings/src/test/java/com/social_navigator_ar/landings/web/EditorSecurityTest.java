package com.social_navigator_ar.landings.web;

import com.social_navigator_ar.landings.auth.ProviderIdentity;
import com.social_navigator_ar.landings.auth.SharedSessionReader;
import com.social_navigator_ar.landings.config.SecurityConfig;
import com.social_navigator_ar.landings.landing.DraftService;
import com.social_navigator_ar.landings.landing.OwnerAccessService;
import com.social_navigator_ar.landings.media.MediaService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@WebMvcTest(controllers = {AccountController.class, DraftController.class,
        MediaController.class, EditorController.class})
@Import(SecurityConfig.class)
class EditorSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean SharedSessionReader reader;
    @MockitoBean OwnerAccessService access;
    @MockitoBean DraftService drafts;
    @MockitoBean MediaService media;

    @Test
    void pendingOwnerCanReceiveCsrfTokenAndSubmitCreateRequest() throws Exception {
        ProviderIdentity identity = new ProviderIdentity(12L, "owner@example.org", "Owner",
                "SPECIALIST", 11L, "SPECIALIST", "PENDING", "Специалист", null, null, null);
        when(reader.resolve(anyString())).thenReturn(Optional.of(identity));
        Cookie session = new Cookie("SESSION", "mock-session");
        MockHttpServletResponse csrf = mvc.perform(get("/landings/api/csrf").cookie(session))
                .andReturn().getResponse();
        assertEquals(200, csrf.getStatus());
        Cookie csrfCookie = csrf.getCookie("LANDINGS-XSRF-TOKEN");
        assertNotNull(csrfCookie);
        String token = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(csrf.getContentAsString()).path("token").asText();
        MockHttpServletResponse created = mvc.perform(post("/landings/api/my/landing")
                .cookie(session, csrfCookie)
                .header("X-LANDINGS-XSRF-TOKEN", token)
                .contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse();
        assertEquals(201, created.getStatus());
    }

    @Test
    void distinguishesMissingCsrfTokenFromMissingProviderRole() throws Exception {
        ProviderIdentity specialist = new ProviderIdentity(12L, "owner@example.org", "Owner",
                "SPECIALIST", 11L, "SPECIALIST", "PENDING", "Специалист", null, null, null);
        when(reader.resolve(anyString())).thenReturn(Optional.of(specialist));
        MockHttpServletResponse missingToken = mvc.perform(post("/landings/api/my/landing")
                .cookie(new Cookie("SESSION", "mock-session")))
                .andReturn().getResponse();
        assertEquals(403, missingToken.getStatus());
        assertEquals("CSRF_INVALID", new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(missingToken.getContentAsString()).path("error").asText());

        ProviderIdentity regularUser = new ProviderIdentity(18L, "user@example.org", "User",
                "USER", null, null, null, null, null, null, null);
        when(reader.resolve(anyString())).thenReturn(Optional.of(regularUser));
        MockHttpServletResponse noRole = mvc.perform(get("/landings/api/my/landing/draft")
                .cookie(new Cookie("SESSION", "mock-session")))
                .andReturn().getResponse();
        assertEquals(403, noRole.getStatus());
        assertEquals("FORBIDDEN", new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(noRole.getContentAsString()).path("error").asText());
    }
}
