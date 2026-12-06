package com.social_navigator_ar.demo.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class WebResourceConfig implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(WebResourceConfig.class);

    @Value("${upload.path}")
    private String uploadDir;

    private Path uploadPath;

    @PostConstruct
    public void init() throws Exception {
        uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }
        log.info("Раздача /uploads/** из: {} (exists={})", uploadPath, Files.isDirectory(uploadPath));
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path dir = uploadPath != null
                ? uploadPath
                : Paths.get(uploadDir).toAbsolutePath().normalize();
        // toUri() → file:///C:/... на Windows (иначе file:C:\... и 404)
        String location = dir.toUri().toString();
        if (!location.endsWith("/")) location = location + "/";

        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(location, "classpath:/static/uploads/")
                .setCachePeriod(3600);

        log.info("ResourceHandler /uploads/** → {}", location);
    }
}
