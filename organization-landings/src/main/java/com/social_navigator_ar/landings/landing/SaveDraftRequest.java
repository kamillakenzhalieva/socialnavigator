package com.social_navigator_ar.landings.landing;

import com.fasterxml.jackson.databind.JsonNode;

public record SaveDraftRequest(long version, JsonNode document) {
}
