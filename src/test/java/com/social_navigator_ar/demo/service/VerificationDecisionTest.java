package com.social_navigator_ar.demo.service;

import com.social_navigator_ar.demo.model.*;
import com.social_navigator_ar.demo.model.enums.VerificationStatus;
import com.social_navigator_ar.demo.repository.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VerificationDecisionTest {
    final ProviderProfileRepository profiles = mock(ProviderProfileRepository.class);
    final MarkerRepository markers = mock(MarkerRepository.class);
    final ProviderProfileService service = new ProviderProfileService(profiles, markers);

    @Test void approvalAndRecheckSynchronizeMarker() {
        var p = new ProviderProfile(); var m = new Marker(); var admin = new Login();
        p.setMarker(m);
        service.approve(p, admin);
        assertEquals(VerificationStatus.VERIFIED, p.getVerificationStatus());
        assertTrue(m.isPublished()); assertSame(admin, p.getVerifiedBy());
        service.markPendingAfterEdit(p);
        assertEquals(VerificationStatus.PENDING, p.getVerificationStatus());
        assertFalse(m.isPublished()); assertNull(p.getVerifiedBy()); assertNull(p.getVerifiedAt());
    }
    @Test void rejectionReturnsAdminMarkerAndKeepsProviderMarkerHidden() {
        var p = new ProviderProfile(); var m = new Marker(); p.setMarker(m);
        service.reject(p, new Login(), " Причина ");
        assertNull(p.getMarker()); assertTrue(m.isPublished());
        assertEquals("Причина", p.getRejectReason());
        var own = new Marker(); own.setCreatedByProvider(true); p.setMarker(own);
        service.reject(p, new Login(), "Причина");
        assertSame(own, p.getMarker()); assertFalse(own.isPublished());
    }
    @Test void rejectsEmptyReasonBeforeChangingState() {
        var p = new ProviderProfile();
        assertThrows(IllegalArgumentException.class, () -> service.reject(p,new Login()," "));
        verifyNoInteractions(profiles, markers);
    }
}
