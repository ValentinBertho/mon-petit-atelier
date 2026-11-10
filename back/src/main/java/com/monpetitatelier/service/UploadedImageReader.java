package com.monpetitatelier.service;

import com.monpetitatelier.util.ImageFormat;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Reads back an image this application stored itself, to embed it in a PDF.
 *
 * <p>The URL comes from a field an owner can set to anything ({@code garage.logoUrl}). It is
 * only honoured when it names a file of our own storage: a single file name, read inside the
 * upload directory, or fetched from the configured S3 public URL. Anything else — another
 * directory, an internal address, an arbitrary site — is ignored. Whatever is read must also
 * be a raster image, checked on its content.
 */
@Component
@Slf4j
public class UploadedImageReader {

    static final int MAX_BYTES = 5 * 1024 * 1024;

    // Names produced by the storage services: a UUID and an extension, nothing else.
    private static final Pattern STORED_FILE_NAME = Pattern.compile("[A-Za-z0-9_-]{1,64}\\.[A-Za-z0-9]{1,5}");

    private final Path uploadDir;
    private final String localBaseUrl;
    private final String s3PublicUrl;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public UploadedImageReader(@Value("${app.upload.dir:uploads}") String uploadDir,
                               @Value("${app.upload.base-url:/api/uploads}") String localBaseUrl,
                               @Value("${storage.s3.public-url:}") String s3PublicUrl) {
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.localBaseUrl = withTrailingSlash(localBaseUrl);
        this.s3PublicUrl = s3PublicUrl == null || s3PublicUrl.isBlank() ? null : withTrailingSlash(s3PublicUrl);
    }

    /** Returns the image as a {@code data:} URL, or empty when it is not one of our stored images. */
    public Optional<String> toDataUrl(String url) {
        if (url == null || url.isBlank()) return Optional.empty();
        try {
            Optional<byte[]> bytes = readLocal(url);
            if (bytes.isEmpty()) bytes = readFromS3(url);
            return bytes.flatMap(UploadedImageReader::asDataUrl);
        } catch (Exception e) {
            log.warn("[Storage] Image stockée illisible : {}", e.getMessage());
            return Optional.empty();
        }
    }

    private Optional<byte[]> readLocal(String url) throws IOException {
        Optional<String> name = storedFileName(url, localBaseUrl);
        if (name.isEmpty()) return Optional.empty();
        Path file = uploadDir.resolve(name.get()).normalize();
        if (!file.getParent().equals(uploadDir) || !Files.isRegularFile(file)) return Optional.empty();
        if (Files.size(file) > MAX_BYTES) return Optional.empty();
        return Optional.of(Files.readAllBytes(file));
    }

    private Optional<byte[]> readFromS3(String url) throws IOException, InterruptedException {
        if (s3PublicUrl == null) return Optional.empty();
        Optional<String> name = storedFileName(url, s3PublicUrl);
        if (name.isEmpty()) return Optional.empty();
        HttpRequest request = HttpRequest.newBuilder(URI.create(s3PublicUrl + name.get()))
                .timeout(Duration.ofSeconds(5))
                .GET()
                .build();
        HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = response.body()) {
            if (response.statusCode() != 200) return Optional.empty();
            byte[] bytes = in.readNBytes(MAX_BYTES + 1);
            return bytes.length > MAX_BYTES ? Optional.empty() : Optional.of(bytes);
        }
    }

    /** The file name when {@code url} is exactly {@code base} followed by a stored file name. */
    static Optional<String> storedFileName(String url, String base) {
        if (!url.startsWith(base)) return Optional.empty();
        String name = url.substring(base.length());
        return STORED_FILE_NAME.matcher(name).matches() ? Optional.of(name) : Optional.empty();
    }

    private static Optional<String> asDataUrl(byte[] bytes) {
        return ImageFormat.detect(Arrays.copyOf(bytes, Math.min(bytes.length, ImageFormat.SIGNATURE_LENGTH)))
                .map(format -> "data:" + format.mimeType() + ";base64," + Base64.getEncoder().encodeToString(bytes));
    }

    private static String withTrailingSlash(String base) {
        return base.endsWith("/") ? base : base + "/";
    }
}
