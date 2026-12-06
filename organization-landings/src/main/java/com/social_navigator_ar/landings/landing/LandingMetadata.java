package com.social_navigator_ar.landings.landing;

import java.util.UUID;

public record LandingMetadata(UUID id, String slug, UUID publishedRevisionId) {
    public boolean published() {
        return publishedRevisionId != null;
    }
}
