package com.monpetitatelier.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Localisation d'une adresse, contre un faux service de géocodage local. */
class GeocodingServiceTest {

    private HttpServer server;
    private final AtomicReference<String> body = new AtomicReference<>();
    private final AtomicInteger status = new AtomicInteger(200);
    private final AtomicReference<String> lastQuery = new AtomicReference<>();
    private GeocodingService service;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/geocodage/search", exchange -> {
            lastQuery.set(exchange.getRequestURI().getRawQuery());
            byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status.get(), bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        service = new GeocodingService(new ObjectMapper(),
                "http://127.0.0.1:" + server.getAddress().getPort() + "/geocodage", true);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static String feature(double lon, double lat, double score) {
        return """
                {"type":"FeatureCollection","features":[{"type":"Feature",
                 "geometry":{"type":"Point","coordinates":[%s,%s]},
                 "properties":{"label":"12 Rue du Port 56000 Vannes","score":%s}}]}
                """.formatted(lon, lat, score);
    }

    @Test
    @DisplayName("Adresse trouvée : latitude et longitude dans le bon ordre (GeoJSON = longitude d'abord)")
    void found() {
        body.set(feature(-2.7603, 47.6582, 0.93));

        var result = service.locate("12 rue du Port", "56000", "Vannes");

        assertThat(result).isPresent();
        assertThat(result.get().latitude()).isEqualTo(47.6582);
        assertThat(result.get().longitude()).isEqualTo(-2.7603);
        assertThat(lastQuery.get()).contains("postcode=56000").contains("limit=1");
    }

    @Test
    @DisplayName("Résultat trop incertain ou aucun résultat : pas de position")
    void lowScoreOrNothing() {
        body.set(feature(-2.76, 47.65, 0.31));
        assertThat(service.locate("zzz", "56000", "Vannes")).isEmpty();

        body.set("{\"type\":\"FeatureCollection\",\"features\":[]}");
        assertThat(service.locate("zzz", "56000", "Vannes")).isEmpty();
    }

    @Test
    @DisplayName("Service en erreur : exception, l'adresse n'est pas jugée introuvable")
    void serviceDown() {
        status.set(503);
        body.set("indisponible");
        assertThatThrownBy(() -> service.locate("12 rue du Port", "56000", "Vannes"))
                .isInstanceOf(GeocodingService.GeocodingUnavailableException.class);
    }

    @Test
    @DisplayName("Adresse vide : aucun appel")
    void emptyAddress() {
        body.set(feature(0, 0, 1));
        assertThat(service.locate(null, " ", null)).isEmpty();
        assertThat(lastQuery.get()).isNull();
    }
}
