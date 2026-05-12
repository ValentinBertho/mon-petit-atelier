package com.monpetitatelier.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.net.URI;
import java.util.UUID;

/**
 * S3-compatible object storage — activated by {@code storage.type=s3}.
 *
 * Works with any S3-compatible backend:
 *   - Railway Object Storage (Cloudflare R2)
 *   - AWS S3
 *   - MinIO (self-hosted)
 *
 * Required env vars:
 *   S3_ENDPOINT     — full endpoint URL, e.g. https://<id>.r2.cloudflarestorage.com
 *   S3_BUCKET       — bucket name
 *   S3_ACCESS_KEY   — access key / key ID
 *   S3_SECRET_KEY   — secret key
 *   S3_REGION       — region string, use "auto" for Cloudflare R2
 *   S3_PUBLIC_URL   — base public URL for serving uploaded files,
 *                     e.g. https://pub-<id>.r2.dev  (R2 public bucket URL)
 *                     or   https://s3.amazonaws.com/<bucket>  (AWS public bucket)
 */
@Service
@ConditionalOnProperty(name = "storage.type", havingValue = "s3")
@Slf4j
public class S3StorageService implements StorageService {

    @Value("${storage.s3.endpoint}")
    private String endpoint;

    @Value("${storage.s3.bucket}")
    private String bucket;

    @Value("${storage.s3.access-key}")
    private String accessKey;

    @Value("${storage.s3.secret-key}")
    private String secretKey;

    @Value("${storage.s3.region:auto}")
    private String region;

    @Value("${storage.s3.public-url}")
    private String publicUrl;

    private S3Client s3Client;

    @PostConstruct
    private void init() {
        s3Client = S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .forcePathStyle(true) // required for MinIO and Cloudflare R2
                .build();
        log.info("[Storage/S3] Connecté — endpoint={} bucket={}", endpoint, bucket);
    }

    @Override
    public String store(MultipartFile file) throws IOException {
        String originalFilename = file.getOriginalFilename();
        String extension = (originalFilename != null && originalFilename.contains("."))
                ? originalFilename.substring(originalFilename.lastIndexOf('.'))
                : ".jpg";

        String key = UUID.randomUUID() + extension;
        String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";

        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .contentType(contentType)
                        .contentLength(file.getSize())
                        .build(),
                RequestBody.fromInputStream(file.getInputStream(), file.getSize())
        );

        String url = (publicUrl.endsWith("/") ? publicUrl : publicUrl + "/") + key;
        log.info("[Storage/S3] Fichier uploadé : {}", url);
        return url;
    }

    @Override
    public void delete(String url) {
        if (url == null || url.isBlank()) return;
        String key = url.substring(url.lastIndexOf('/') + 1);
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
            log.info("[Storage/S3] Fichier supprimé : {}", key);
        } catch (Exception e) {
            log.warn("[Storage/S3] Impossible de supprimer {} : {}", key, e.getMessage());
        }
    }
}
