package com.monpetitatelier.repository;

import com.monpetitatelier.security.DuplicateSubmissionFilter;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Un envoi reçu deux fois ne crée qu'une fois : la table request_replays tourne sur une vraie
 * base, deux fils en même temps comme un double appui sur « Enregistrer ».
 */
@JpaSliceTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DuplicateSubmissionTest {

    private static final String BODY = "{\"lastName\":\"Durand\",\"plate\":\"AB-123-CD\"}";

    @Autowired private JdbcTemplate jdbcTemplate;
    private DuplicateSubmissionFilter filter;
    private final AtomicInteger created = new AtomicInteger();

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS request_replays (id uuid DEFAULT random_uuid() PRIMARY KEY, "
                + "request_hash varchar(64) NOT NULL UNIQUE, status_code int, response_body text, "
                + "created_at timestamp NOT NULL, updated_at timestamp)");
        filter = new DuplicateSubmissionFilter(jdbcTemplate);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.execute("DROP TABLE request_replays");
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Deux envois identiques en même temps : une seule création, la même réponse aux deux")
    void concurrentDuplicateCreatesOnce() throws Exception {
        CompletableFuture<MockHttpServletResponse> first = CompletableFuture.supplyAsync(() -> send(BODY, slowCreate(201)));
        CompletableFuture<MockHttpServletResponse> second = CompletableFuture.supplyAsync(() -> send(BODY, slowCreate(201)));

        List<MockHttpServletResponse> responses = List.of(first.get(), second.get());
        assertThat(created).hasValue(1);
        assertThat(responses).allSatisfy(r -> {
            assertThat(r.getStatus()).isEqualTo(201);
            assertThat(r.getContentAsString()).isEqualTo("{\"id\":\"or-1\"}");
        });
    }

    @Test
    @DisplayName("Un premier envoi refusé ne bloque pas le second")
    void refusedFirstAttemptCanBeRetried() {
        send(BODY, slowCreate(400));
        send(BODY, slowCreate(201));
        assertThat(created).hasValue(2);
    }

    @Test
    @DisplayName("Deux envois différents créent deux fois")
    void differentContentIsNotADuplicate() {
        send(BODY, slowCreate(201));
        send(BODY.replace("Durand", "Martin"), slowCreate(201));
        assertThat(created).hasValue(2);
    }

    @Test
    @DisplayName("Le même contenu envoyé par deux comptes n'est pas un doublon")
    void otherAccountIsNotADuplicate() {
        send(BODY, slowCreate(201));
        sendAs("autre@atelier.fr", BODY, slowCreate(201));
        assertThat(created).hasValue(2);
    }

    private FilterChain slowCreate(int status) {
        return (request, response) -> {
            String body = new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertThat(body).contains("plate");
            created.incrementAndGet();
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            ((jakarta.servlet.http.HttpServletResponse) response).setStatus(status);
            response.setContentType("application/json");
            response.getWriter().write("{\"id\":\"or-1\"}");
        };
    }

    private MockHttpServletResponse send(String body, FilterChain chain) {
        return sendAs("gerant@atelier.fr", body, chain);
    }

    private MockHttpServletResponse sendAs(String account, String body, FilterChain chain) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                account, null, List.of(new SimpleGrantedAuthority("ROLE_GARAGE_OWNER"))));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/garages/g-1/counter-intakes");
        request.setContentType("application/json");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        MockHttpServletResponse response = new MockHttpServletResponse();
        try {
            filter.doFilter(request, response, chain);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return response;
    }
}
