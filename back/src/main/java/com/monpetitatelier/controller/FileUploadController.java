package com.monpetitatelier.controller;

import com.monpetitatelier.service.StorageService;
import com.monpetitatelier.util.ImageFormat;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/upload")
@RequiredArgsConstructor
@Slf4j
public class FileUploadController {

    private final StorageService storageService;

    @PostMapping
    public ResponseEntity<Map<String, String>> upload(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Fichier vide"));
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            return ResponseEntity.badRequest().body(Map.of("error", "Fichier trop volumineux (max 5 Mo)"));
        }
        // Le nom et le Content-Type envoyés par le client sont falsifiables : le format est lu dans
        // le contenu (magic bytes), et c'est lui qui fixe l'extension et le type du fichier stocké.
        Optional<ImageFormat> format = ImageFormat.detect(readHeader(file));
        if (format.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error",
                    "Format non autorisé. Seules les images JPEG, PNG, GIF ou WebP sont acceptées."));
        }

        String url = storageService.store(file, format.get());
        return ResponseEntity.ok(Map.of("url", url));
    }

    private byte[] readHeader(MultipartFile file) throws IOException {
        try (var in = file.getInputStream()) {
            return in.readNBytes(ImageFormat.SIGNATURE_LENGTH);
        }
    }
}
