package com.social_navigator_ar.demo.model;

import com.social_navigator_ar.demo.model.enums.VerificationStatus;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class ProviderPriorityTest {
    @Test void priorityRequiresUnexpiredVerifiedAndPublished() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        ProviderProfile profile = new ProviderProfile();
        Marker marker = new Marker();
        profile.setMarker(marker);
        profile.setVerificationStatus(VerificationStatus.VERIFIED);
        profile.setPriorityUntil(now.plusSeconds(1));
        assertTrue(profile.isPriorityActiveAt(now));
        assertFalse(profile.isPriorityActiveAt(now.plusSeconds(1)));
        marker.setPublished(false);
        assertFalse(profile.isPriorityActiveAt(now));
        marker.setPublished(true);
        profile.setVerificationStatus(VerificationStatus.REJECTED);
        assertFalse(profile.isPriorityActiveAt(now));
    }
}
