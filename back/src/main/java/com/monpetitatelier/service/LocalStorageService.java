package com.monpetitatelier.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * Local filesystem storage — used in development and when {@code storage.type=local} (default).
 * Files are written to the directory configured by {@code app.upload.dir}.
 */
@Service
@ConditionalOnProperty(name = "storage.type", havingValue = "local", matchIfMissing = true)
@Slf4j
public class LocalStorageService implements StorageService {

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Value("${app.upload.base-url:/api/uploads}")
    private String uploadBaseUrl;

    @Override
    public String store(MultipartFile file) throws IOException {
        String originalFilename = file.getOriginalFilename();
        String extension = (originalFilename != null && originalFilename.contains("."))
                ? originalFilename.substring(originalFilename.lastIndexOf('.'))
                : ".jpg";

        String filename = UUID.randomUUID() + extension;
        Path uploadPath = Paths.get(uploadDir).toAbsolutePath();
        Files.createDirectories(uploadPath);
        Files.copy(file.getInputStream(), uploadPath.resolve(filename));

        String url = (uploadBaseUrl.endsWith("/") ? uploadBaseUrl : uploadBaseUrl + "/") + filename;
        log.info("[Storage/local] Fichier enregistré : {}", url);
        return url;
    }

    @Override
    public void delete(String url) {
        if (url == null || url.isBlank()) return;
        String filename = url.substring(url.lastIndexOf('/') + 1);
        try {
            Path file = Paths.get(uploadDir).toAbsolutePath().resolve(filename);
            Files.deleteIfExists(file);
            log.info("[Storage/local] Fichier supprimé : {}", filename);
        } catch (IOException e) {
            log.warn("[Storage/local] Impossible de supprimer {} : {}", filename, e.getMessage());
        }
    }
}
