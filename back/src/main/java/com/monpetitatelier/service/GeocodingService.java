package com.monpetitatelier.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Localise une adresse postale française avec le service de géocodage de l'État (Base Adresse
 * Nationale, servie par la Géoplateforme de l'IGN). Gratuit, sans clé, 50 requêtes/s par IP.
 *
 * <p>Seule l'adresse est envoyée, jamais le nom de l'atelier. Un résultat trop incertain est
 * écarté : mieux vaut pas de position qu'une position fausse dans un futur annuaire.
 */
@Service
@Slf4j
public class GeocodingService {

    /** En dessous, le service a deviné plus qu'il n'a trouvé (score de 0 à 1). */
    static final double MIN_SCORE = 0.5;

    private final ObjectMapper objectMapper;
    private final String baseUrl;
    private final boolean enabled;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public GeocodingService(ObjectMapper objectMapper,
                            @Value("${app.geocoding.base-url:https://data.geopf.fr/geocodage}") String baseUrl,
                            @Value("${app.geocoding.enabled:true}") boolean enabled) {
        this.objectMapper = objectMapper;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.enabled = enabled;
    }

    public record Coordinates(double latitude, double longitude) {
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Position de l'adresse, ou vide si elle est introuvable ou trop incertaine.
     *
     * @throws GeocodingUnavailableException si le service ne répond pas correctement : l'adresse
     *         n'est alors pas jugée introuvable, la tentative sera refaite
     */
    public Optional<Coordinates> locate(String addressLine, String zipCode, String city) {
        String query = Stream.of(addressLine, zipCode, city)
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .collect(Collectors.joining(" "));
        if (query.length() < 3) {
            return Optional.empty();
        }

        StringBuilder url = new StringBuilder(baseUrl)
                .append("/search?limit=1&q=")
                .append(URLEncoder.encode(query, StandardCharsets.UTF_8));
        if (zipCode != null && zipCode.trim().matches("\\d{5}")) {
            url.append("&postcode=").append(zipCode.trim());
        }

        HttpResponse<String> response;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url.toString()))
                    .timeout(Duration.ofSeconds(10))
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GeocodingUnavailableException("Géocodage interrompu", e);
        } catch (Exception e) {
            throw new GeocodingUnavailableException("Service de géocodage injoignable", e);
        }

        if (response.statusCode() != 200) {
            throw new GeocodingUnavailableException("Service de géocodage en erreur : HTTP " + response.statusCode(), null);
        }
        return parse(response.body());
    }

    Optional<Coordinates> parse(String body) {
        try {
            JsonNode features = objectMapper.readTree(body).path("features");
            if (!features.isArray() || features.isEmpty()) {
                return Optional.empty();
            }
            JsonNode best = features.get(0);
            double score = best.path("properties").path("score").asDouble(0);
            JsonNode coordinates = best.path("geometry").path("coordinates");
            if (score < MIN_SCORE || !coordinates.isArray() || coordinates.size() < 2) {
                return Optional.empty();
            }
            // GeoJSON : longitude d'abord, latitude ensuite.
            return Optional.of(new Coordinates(coordinates.get(1).asDouble(), coordinates.get(0).asDouble()));
        } catch (Exception e) {
            throw new GeocodingUnavailableException("Réponse de géocodage illisible", e);
        }
    }

    public static class GeocodingUnavailableException extends RuntimeException {
        public GeocodingUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
