package com.monpetitatelier.controller;

import com.monpetitatelier.service.StorageService;
import com.monpetitatelier.util.ImageFormat;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The stored type comes from the file's content, never from the name or type sent by the client. */
class FileUploadControllerTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H'};

    private final StorageService storage = mock(StorageService.class);
    private final FileUploadController controller = new FileUploadController(storage);

    @Test
    void anImageNamedLikeAWebPageIsStoredAsAnImage() throws Exception {
        var file = new MockMultipartFile("file", "page.html", "text/html", PNG);
        when(storage.store(any(), any())).thenReturn("/api/uploads/x.png");

        assertThat(controller.upload(file).getStatusCode().value()).isEqualTo(200);
        verify(storage).store(eq(file), eq(ImageFormat.PNG));
    }

    @Test
    void aWebPageDeclaredAsAnImageIsRefused() throws Exception {
        var file = new MockMultipartFile("file", "logo.png", "image/png",
                "<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>".getBytes());

        assertThat(controller.upload(file).getStatusCode().value()).isEqualTo(400);
        verify(storage, never()).store(any(), any());
    }
}
