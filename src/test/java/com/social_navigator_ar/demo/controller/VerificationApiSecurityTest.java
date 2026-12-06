package com.social_navigator_ar.demo.controller;

import com.social_navigator_ar.demo.config.SecurityConfig;
import com.social_navigator_ar.demo.repository.*;
import com.social_navigator_ar.demo.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(VerificationApiController.class)
@Import({SecurityConfig.class, VerificationApiErrors.class})
class VerificationApiSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean ProviderProfileRepository profiles;
    @MockitoBean ProviderDocumentRepository documents;
    @MockitoBean LoginRepository users;
    @MockitoBean ProviderProfileService decisions;
    @MockitoBean DocumentStorageService storage;

    MockHttpSession session(String role) {
        var session = new MockHttpSession();
        var auth = new UsernamePasswordAuthenticationToken("admin@example.org", "unused",
                AuthorityUtils.createAuthorityList(role));
        session.setAttribute("SPRING_SECURITY_CONTEXT", new SecurityContextImpl(auth));
        return session;
    }
    @Test void accessAndCsrfAreEnforced() throws Exception {
        mvc.perform(get("/api/admin/verifications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/verifications").session(session("ROLE_USER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/verifications").session(session("ROLE_ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        mvc.perform(post("/api/admin/verifications/1/approve").session(session("ROLE_ADMIN")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    }
    @Test void tokenFromJsonWorksAndValidationIsJson() throws Exception {
        var session = session("ROLE_ADMIN");
        var response = mvc.perform(get("/api/admin/verifications/csrf").session(session))
                .andExpect(status().isOk()).andReturn().getResponse();
        var json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(response.getContentAsString());
        mvc.perform(post("/api/admin/verifications/1/reject").session(session)
                .cookie(response.getCookies()).header(json.get("headerName").asText(), json.get("token").asText())
                .contentType("application/json").content("{\"reason\":\" \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }
}
