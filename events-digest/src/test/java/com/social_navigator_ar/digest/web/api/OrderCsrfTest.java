package com.social_navigator_ar.digest.web.api;

import com.social_navigator_ar.digest.config.DigestProperties;
import com.social_navigator_ar.digest.config.SecurityConfig;
import com.social_navigator_ar.digest.integration.*;
import com.social_navigator_ar.digest.service.OrderService;
import com.social_navigator_ar.digest.service.OrderViewService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.Optional;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderApiController.class)
@Import({SecurityConfig.class, DigestProperties.class, CurrentUserProvider.class})
class OrderCsrfTest {
    @Autowired MockMvc mvc;
    @MockitoBean SharedSessionService sessions;
    @MockitoBean OrderService orders;
    @MockitoBean OrderViewService views;

    @Test void providerCanSubmitWithDigestCookieAndMissingTokenIsExplained() throws Exception {
        DigestUser provider = new DigestUser(1L, "owner@example.ru", "Владелец", false, "ORGANIZATION", 2L, "ORGANIZATION", true, "Организация", 3L);
        when(sessions.resolveUserCached("session")).thenReturn(Optional.of(provider));
        Cookie session = new Cookie("SESSION", "session");
        Cookie csrf = mvc.perform(get("/digest/login-required").cookie(session)).andReturn().getResponse().getCookie("DIGEST-XSRF-TOKEN");
        org.junit.jupiter.api.Assertions.assertNotNull(csrf);
        mvc.perform(post("/api/digest/orders").cookie(session, csrf).header("X-XSRF-TOKEN", csrf.getValue())
                .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/digest/orders").cookie(session, csrf).contentType("application/json").content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.error").value("CSRF_INVALID"));
    }
}
