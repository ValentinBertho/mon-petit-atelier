package com.monpetitatelier.controller;

import com.monpetitatelier.service.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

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
        // Le Content-Type déclaré par le client est falsifiable : on valide le CONTENU réel
        // (magic bytes) et on n'accepte que des images matricielles. Cela bloque les fichiers
        // HTML/SVG/JS déguisés en image (vecteur de stored-XSS).
        byte[] header = readHeader(file);
        if (!isAllowedRasterImage(header)) {
            return ResponseEntity.badRequest().body(Map.of("error",
                    "Format non autorisé. Seules les images JPEG, PNG, GIF ou WebP sont acceptées."));
        }

        String url = storageService.store(file);
        return ResponseEntity.ok(Map.of("url", url));
    }

    private byte[] readHeader(MultipartFile file) throws IOException {
        try (var in = file.getInputStream()) {
            return in.readNBytes(16);
        }
    }

    /** Vérifie la signature binaire : JPEG, PNG, GIF87a/89a, WebP (RIFF…WEBP). */
    private boolean isAllowedRasterImage(byte[] b) {
        if (b == null || b.length < 12) return false;
        // JPEG : FF D8 FF
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return true;
        // PNG : 89 50 4E 47 0D 0A 1A 0A
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && (b[4] & 0xFF) == 0x0D && (b[5] & 0xFF) == 0x0A
                && (b[6] & 0xFF) == 0x1A && (b[7] & 0xFF) == 0x0A) return true;
        // GIF : "GIF87a" ou "GIF89a"
        if (b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8'
                && (b[4] == '7' || b[4] == '9') && b[5] == 'a') return true;
        // WebP : "RIFF" .... "WEBP"
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return true;
        return false;
    }
}
