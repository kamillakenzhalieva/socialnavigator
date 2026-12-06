package com.social_navigator_ar.landings.media;

import java.util.UUID;

public record MediaView(UUID id, String filename, String mimeType, long sizeBytes,
                        int width, int height, String url) {
}
