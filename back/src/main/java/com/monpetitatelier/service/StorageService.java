package com.monpetitatelier.service;

import com.monpetitatelier.util.ImageFormat;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Abstraction over file storage backends (local filesystem or S3-compatible object storage).
 * The active implementation is selected by the {@code storage.type} property:
 *   - {@code local} (default): stores files on the local filesystem
 *   - {@code s3}: uploads files to any S3-compatible endpoint (AWS S3, Railway / Cloudflare R2, MinIO…)
 */
public interface StorageService {

    /**
     * Store a file and return its publicly accessible URL.
     *
     * @param file   the uploaded multipart file
     * @param format the format read from the file's content, which sets its extension and type
     * @return absolute URL that can be used to retrieve the file
     * @throws IOException on any I/O failure
     */
    String store(MultipartFile file, ImageFormat format) throws IOException;

    /**
     * Delete a file by its public URL. No-op if url is null or file does not exist.
     */
    void delete(String url);
}
