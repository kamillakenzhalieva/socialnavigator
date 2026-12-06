package com.social_navigator_ar.landings.media;

import com.social_navigator_ar.landings.auth.ProviderIdentity;
import com.social_navigator_ar.landings.landing.OwnerAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Service
public class MediaService {
    private static final int MAX_FILES = 30;
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private final JdbcTemplate jdbc;
    private final OwnerAccessService access;
    private final MediaStorage storage;

    public MediaService(JdbcTemplate jdbc, OwnerAccessService access, MediaStorage storage) {
        this.jdbc = jdbc;
        this.access = access;
        this.storage = storage;
    }

    public MediaView upload(ProviderIdentity identity, MultipartFile file) {
        long providerId = access.requireProvider(identity);
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM landings.media_asset WHERE provider_id = ? AND status = 'READY'",
                Integer.class, providerId);
        if (count != null && count >= MAX_FILES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Лимит: 30 изображений");
        }
        if (file == null || file.isEmpty() || file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Изображение должно быть не больше 5 МБ");
        }
        try {
            byte[] bytes = file.getBytes();
            String extension;
            String mimeType;
            if (isPng(bytes)) {
                extension = "png";
                mimeType = "image/png";
            } else if (isJpeg(bytes)) {
                extension = "jpg";
                mimeType = "image/jpeg";
            } else {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Допустимы PNG и JPEG");
            }
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0
                    || image.getWidth() > 6000 || image.getHeight() > 6000
                    || (long) image.getWidth() * image.getHeight() > 25_000_000L) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Недопустимый размер изображения");
            }
            UUID id = UUID.randomUUID();
            String key = storage.store(providerId, id, extension, bytes);
            String filename = safeFilename(file.getOriginalFilename());
            try {
                jdbc.update("""
                        INSERT INTO landings.media_asset
                            (id, provider_id, uploaded_by_user_id, storage_key,
                             original_filename, mime_type, size_bytes, width, height)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """, id, providerId, identity.userId(), key, filename,
                        mimeType, bytes.length, image.getWidth(), image.getHeight());
            } catch (RuntimeException ex) {
                storage.delete(key);
                throw ex;
            }
            return new MediaView(id, filename, mimeType, bytes.length,
                    image.getWidth(), image.getHeight(), fileUrl(id));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Не удалось сохранить изображение", ex);
        }
    }

    public List<MediaView> list(ProviderIdentity identity) {
        long providerId = access.requireProvider(identity);
        return jdbc.query("""
                SELECT id, original_filename, mime_type, size_bytes, width, height
                FROM landings.media_asset
                WHERE provider_id = ? AND status = 'READY'
                ORDER BY created_at DESC
                """, (rs, row) -> {
            UUID id = rs.getObject("id", UUID.class);
            return new MediaView(id, rs.getString("original_filename"),
                    rs.getString("mime_type"), rs.getLong("size_bytes"),
                    rs.getInt("width"), rs.getInt("height"), fileUrl(id));
        }, providerId);
    }

    public StoredMedia ownedFile(ProviderIdentity identity, UUID mediaId) {
        long providerId = access.requireProvider(identity);
        List<StoredMedia> found = jdbc.query("""
                SELECT storage_key, mime_type FROM landings.media_asset
                WHERE id = ? AND provider_id = ? AND status = 'READY'
                """, (rs, row) -> new StoredMedia(rs.getString("storage_key"),
                rs.getString("mime_type")), mediaId, providerId);
        return found.stream().findFirst().orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Изображение не найдено"));
    }

    public byte[] read(StoredMedia media) {
        try {
            return storage.read(media.storageKey());
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Файл изображения не найден", ex);
        }
    }

    private String safeFilename(String raw) {
        String name = raw == null ? "image" : raw.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).trim();
        return name.isBlank() ? "image" : name.substring(0, Math.min(name.length(), 255));
    }

    private boolean isPng(byte[] bytes) {
        return bytes.length > 8 && (bytes[0] & 255) == 137 && bytes[1] == 80
                && bytes[2] == 78 && bytes[3] == 71 && bytes[4] == 13
                && bytes[5] == 10 && bytes[6] == 26 && bytes[7] == 10;
    }

    private boolean isJpeg(byte[] bytes) {
        return bytes.length > 3 && (bytes[0] & 255) == 255 && (bytes[1] & 255) == 216
                && (bytes[2] & 255) == 255;
    }

    private String fileUrl(UUID id) {
        return "/landings/api/my/media/" + id + "/file";
    }

    public record StoredMedia(String storageKey, String mimeType) {}
}
