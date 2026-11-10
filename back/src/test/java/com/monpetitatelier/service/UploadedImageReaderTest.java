package com.monpetitatelier.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The garage logo URL is free text set by the owner, and it is read by the server to build PDFs.
 * Only files of our own storage may come out of it.
 */
class UploadedImageReaderTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H'};

    @TempDir
    Path root;

    private Path uploads;
    private UploadedImageReader reader;

    @BeforeEach
    void setUp() throws Exception {
        uploads = Files.createDirectories(root.resolve("uploads"));
        Files.writeString(root.resolve("secret.txt"), "DB_PASSWORD=hunter2");
        reader = new UploadedImageReader(uploads.toString(), "/api/uploads", "https://cdn.example.com/bucket");
    }

    @Test
    void readsAnImageStoredInTheUploadDirectory() throws Exception {
        Files.write(uploads.resolve("0b7f.png"), PNG);

        assertThat(reader.toDataUrl("/api/uploads/0b7f.png"))
                .hasValueSatisfying(url -> assertThat(url).startsWith("data:image/png;base64,"));
    }

    @Test
    void refusesToLeaveTheUploadDirectory() {
        assertThat(reader.toDataUrl("/api/uploads/../secret.txt")).isEmpty();
        assertThat(reader.toDataUrl("/api/uploads/..%2Fsecret.txt")).isEmpty();
        assertThat(reader.toDataUrl("../secret.txt")).isEmpty();
        assertThat(reader.toDataUrl(root.resolve("secret.txt").toString())).isEmpty();
    }

    @Test
    void ignoresAStoredFileThatIsNotAnImage() throws Exception {
        Files.writeString(uploads.resolve("page.png"), "<html><script>alert(1)</script></html>");

        assertThat(reader.toDataUrl("/api/uploads/page.png")).isEmpty();
    }

    @Test
    void neverFetchesAnAddressOutsideTheStorage() {
        // Internal metadata service, an arbitrary site, a look-alike host: none is requested.
        assertThat(reader.toDataUrl("http://169.254.169.254/latest/meta-data/iam")).isEmpty();
        assertThat(reader.toDataUrl("https://attacker.example/logo.png")).isEmpty();
        assertThat(reader.toDataUrl("https://cdn.example.com/bucket.attacker.example/logo.png")).isEmpty();
        assertThat(reader.toDataUrl("https://cdn.example.com/bucket/../other/logo.png")).isEmpty();
    }

    @Test
    void acceptsOnlyAPlainFileNameAfterTheStorageBase() {
        assertThat(UploadedImageReader.storedFileName("https://cdn.example.com/bucket/3f2a-9c.webp",
                "https://cdn.example.com/bucket/")).contains("3f2a-9c.webp");
        assertThat(UploadedImageReader.storedFileName("https://cdn.example.com/bucket/a/b.png",
                "https://cdn.example.com/bucket/")).isEmpty();
        assertThat(UploadedImageReader.storedFileName("https://cdn.example.com/bucket/b.png?x=1",
                "https://cdn.example.com/bucket/")).isEmpty();
    }
}
