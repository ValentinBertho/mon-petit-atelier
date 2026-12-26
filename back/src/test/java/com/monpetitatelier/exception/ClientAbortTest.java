package com.monpetitatelier.exception;

import com.monpetitatelier.service.admin.ServerErrorRecorder;
import org.apache.catalina.connector.ClientAbortException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Page quittée avant la fin de la réponse")
class ClientAbortTest {

    @RestController
    static class Routes {
        @GetMapping("/left")
        String left() throws IOException {
            throw new ClientAbortException(new IOException("Broken pipe"));
        }

        @GetMapping("/broken")
        String broken() {
            throw new RuntimeException("panne");
        }
    }

    private final ServerErrorRecorder recorder = mock(ServerErrorRecorder.class);
    private final MockMvc mvc = build();

    private MockMvc build() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        handler.setServerErrorRecorder(recorder);
        return MockMvcBuilders.standaloneSetup(new Routes()).setControllerAdvice(handler).build();
    }

    @Test
    @DisplayName("Un départ n'est pas compté comme une erreur du serveur")
    void leavingIsNotAServerError() throws Exception {
        mvc.perform(get("/left")).andExpect(content().string(""));

        assertThat(mockingDetails(recorder).getInvocations()).isEmpty();
    }

    @Test
    @DisplayName("Une vraie panne l'est toujours")
    void realFailureIsStillCounted() throws Exception {
        mvc.perform(get("/broken")).andExpect(status().isInternalServerError());

        assertThat(mockingDetails(recorder).getInvocations()).isNotEmpty();
    }
}
