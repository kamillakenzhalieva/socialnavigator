package com.social_navigator_ar.demo.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Хранение подтверждающих документов (PDF/JPG/PNG) во ВНЕШНЕЙ папке (documents.storage-path).
 * Папка НЕ публикуется как статический ресурс — скачивание только через контроллер с проверкой прав.
 * В отличие от {@link FileStorageService}, файлы не обрезаются и не сжимаются.
 */
@Service
public class DocumentStorageService {

    @Value("${documents.storage-path}")
    private String storagePath;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf", "image/jpeg", "image/png");
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024; // 10 МБ

    @PostConstruct
    public void init() {
        try {
            Path root = Paths.get(storagePath).toAbsolutePath().normalize();
            if (!Files.exists(root)) {
                Files.createDirectories(root);
            }
            System.out.println("📁 Папка документов: " + root);
        } catch (IOException e) {
            throw new RuntimeException("Не удалось создать папку для документов", e);
        }
    }

    /**
     * Сохраняет файл в подпапку profile-{profileId}. Возвращает относительный путь
     * (например "profile-5/uuid-dogovor.pdf"), который хранится в БД.
     */
    public String store(MultipartFile file, Long profileId) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Файл пустой.");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Размер файла превышает 10 МБ.");
        }

        String originalFilename = StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        String extension = getExtension(originalFilename).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Недопустимый формат файла. Разрешены: PDF, JPG, PNG.");
        }

        String contentType = file.getContentType();
        if (contentType != null && !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Недопустимый тип файла: " + contentType);
        }

        Path root = Paths.get(storagePath).toAbsolutePath().normalize();
        Path profileDir = root.resolve("profile-" + profileId).normalize();
        if (!profileDir.startsWith(root)) {
            throw new IllegalArgumentException("Недопустимый путь хранения.");
        }
        Files.createDirectories(profileDir);

        String relative = "profile-" + profileId + "/" + UUID.randomUUID() + "." + extension;
        Path target = root.resolve(relative).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Недопустимый путь к файлу.");
        }

        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        return relative;
    }

    /** Загружает файл как Resource для отдачи в ответе. */
    public Resource loadAsResource(String relativePath) throws IOException {
        Path root = Paths.get(storagePath).toAbsolutePath().normalize();
        Path target = root.resolve(relativePath).normalize();
        if (!target.startsWith(root) || !Files.exists(target)) {
            throw new IOException("Файл не найден: " + relativePath);
        }
        Resource resource = new UrlResource(target.toUri());
        if (!resource.isReadable()) {
            throw new IOException("Файл недоступен для чтения: " + relativePath);
        }
        return resource;
    }

    /** Удаляет файл из внешней папки. Тихая ошибка, если файла нет. */
    public void delete(String relativePath) {
        try {
            Path root = Paths.get(storagePath).toAbsolutePath().normalize();
            Path target = root.resolve(relativePath).normalize();
            if (target.startsWith(root)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException e) {
            System.err.println("Не удалось удалить файл документа: " + relativePath + " — " + e.getMessage());
        }
    }

    private String getExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        return (dotIndex == -1) ? "" : filename.substring(dotIndex + 1);
    }
}
