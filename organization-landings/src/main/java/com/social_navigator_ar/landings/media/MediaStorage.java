package com.social_navigator_ar.landings.media;

import java.io.IOException;
import java.util.UUID;

public interface MediaStorage {
    String store(long providerId, UUID mediaId, String extension, byte[] bytes) throws IOException;
    byte[] read(String storageKey) throws IOException;
    void delete(String storageKey) throws IOException;
}
