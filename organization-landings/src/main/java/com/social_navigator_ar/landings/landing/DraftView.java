package com.social_navigator_ar.landings.landing;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.OffsetDateTime;
import java.util.UUID;

public record DraftView(UUID landingId, String slug, boolean published, long version,
                        JsonNode document, OffsetDateTime updatedAt) {
}
