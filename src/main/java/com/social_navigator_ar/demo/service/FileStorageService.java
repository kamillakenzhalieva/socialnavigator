package com.social_navigator_ar.demo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/**
 * Сохранение загрузок. Полные фото пишутся как есть (быстро).
 * Превью при необходимости уменьшаются до TARGET_* с JPEG quality ~0.82.
 */
@Service
public class FileStorageService {

    @Value("${upload.path}")
    private String uploadDir;

    private static final int TARGET_WIDTH = 800;
    private static final int TARGET_HEIGHT = 600;

    @PostConstruct
    public void init() {
        try {
            Path uploadPath = Paths.get(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }
            System.out.println("📁 Папка загрузки: " + uploadPath.toAbsolutePath());
        } catch (IOException e) {
            throw new RuntimeException("Не удалось создать папку для загрузки", e);
        }
    }

    /** Быстрое сохранение без перекодирования (оригиналы / уже обрезанные JPEG с клиента). */
    public String storeFile(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Не удалось загрузить пустой файл.");
        }
        String originalFilename = StringUtils.cleanPath(
                file.getOriginalFilename() != null ? file.getOriginalFilename() : "photo.jpg");
        String safeFilename = originalFilename.replaceAll("[^a-zA-Z0-9.\\-]", "_");
        if (safeFilename.isBlank()) safeFilename = "photo.jpg";
        String uniqueFilename = UUID.randomUUID() + "-" + safeFilename;
        Path target = Paths.get(uploadDir, uniqueFilename).toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        file.transferTo(target.toFile());
        return "/uploads/" + uniqueFilename;
    }

    /** Уменьшенное превью (если клиент не прислал thumb). */
    public String storeResizedPreview(MultipartFile file, int maxW, int maxH) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Пустой файл");
        }
        BufferedImage original = ImageIO.read(new ByteArrayInputStream(file.getBytes()));
        if (original == null) {
            // не картинка — сохранить как есть
            return storeFile(file);
        }
        int w = original.getWidth();
        int h = original.getHeight();
        double scale = Math.min(1.0, Math.min(maxW / (double) w, maxH / (double) h));
        int nw = Math.max(1, (int) Math.round(w * scale));
        int nh = Math.max(1, (int) Math.round(h * scale));

        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(original, 0, 0, nw, nh, null);
        g.dispose();

        String uniqueFilename = UUID.randomUUID() + "-thumb.jpg";
        Path target = Paths.get(uploadDir, uniqueFilename).toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        writeJpeg(out, target, 0.82f);
        return "/uploads/" + uniqueFilename;
    }

    private static void writeJpeg(BufferedImage img, Path target, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(target.toFile())) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(quality);
            }
            writer.write(null, new IIOImage(img, null, null), param);
        } finally {
            writer.dispose();
        }
    }
}
