package com.social_navigator_ar.demo.controller;

import com.social_navigator_ar.demo.config.SecurityConfig;
import com.social_navigator_ar.demo.model.*;
import com.social_navigator_ar.demo.model.enums.VerificationStatus;
import com.social_navigator_ar.demo.repository.*;
import com.social_navigator_ar.demo.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import java.util.Optional;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CabinetProviderController.class)
@Import(SecurityConfig.class)
class PrioritySecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean LoginRepository users;
    @MockitoBean ProviderProfileRepository profiles;
    @MockitoBean ProviderDocumentRepository documents;
    @MockitoBean MarkerRepository markers;
    @MockitoBean ProviderProfileService service;
    @MockitoBean DocumentStorageService storage;

    @Test void anonymousCannotActivate() throws Exception {
        mvc.perform(post("/cabinet/provider/priority").with(csrf()).param("days", "7"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        verifyNoInteractions(service);
    }

    @Test void csrfIsRequired() throws Exception {
        mvc.perform(post("/cabinet/provider/priority").with(user("owner@example.com")).param("days", "7"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test void pendingProfileCannotActivate() throws Exception {
        Login owner = new Login();
        ProviderProfile profile = new ProviderProfile();
        profile.setMarker(new Marker());
        profile.setVerificationStatus(VerificationStatus.PENDING);
        when(users.findByEmail("owner@example.com")).thenReturn(Optional.of(owner));
        when(service.getOrCreate(owner)).thenReturn(profile);
        mvc.perform(post("/cabinet/provider/priority").with(user("owner@example.com")).with(csrf()).param("days", "7"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("errorMessage"));
        verify(profiles, never()).save(any());
    }

    @Test void suppliedOtherProfileIdCannotTargetAnotherUser() throws Exception {
        Login owner = new Login();
        ProviderProfile profile = new ProviderProfile();
        profile.setMarker(new Marker());
        profile.setVerificationStatus(VerificationStatus.VERIFIED);
        when(users.findByEmail("owner@example.com")).thenReturn(Optional.of(owner));
        when(service.getOrCreate(owner)).thenReturn(profile);
        mvc.perform(post("/cabinet/provider/priority").with(user("owner@example.com")).with(csrf())
                .param("days", "7").param("profileId", "999"))
                .andExpect(status().is3xxRedirection());
        verify(profiles).save(profile);
        verify(profiles, never()).findById(any());
    }
}
