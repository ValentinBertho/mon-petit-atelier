package com.monpetitatelier.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class StartupUrlsLogger {

    private final Environment environment;

    @Value("${server.port:8080}")
    private String serverPort;

    @Value("${server.servlet.context-path:}")
    private String contextPath;

    @Value("${management.endpoints.web.base-path:/actuator}")
    private String actuatorBasePath;

    @EventListener(ApplicationReadyEvent.class)
    public void logUsefulUrls() {
        String host = "localhost";
        String apiBase = normalizePath(contextPath);
        String actuatorPath = normalizePath(actuatorBasePath);

        String baseUrl = "http://" + host + ":" + serverPort;

        log.info("============================================================");
        log.info("🚀 Application démarrée ({})", String.join(",", environment.getActiveProfiles()));
        log.info("API base URL        : {}{}", baseUrl, apiBase);
        log.info("Swagger UI          : {}{}/swagger-ui/index.html", baseUrl, apiBase);
        log.info("OpenAPI docs        : {}{}/v3/api-docs", baseUrl, apiBase);
        log.info("Actuator            : {}{}", baseUrl, actuatorPath);
        log.info("Healthcheck         : {}{}/health", baseUrl, actuatorPath);
        log.info("Health (liveness)   : {}{}/health/liveness", baseUrl, actuatorPath);
        log.info("Health (readiness)  : {}{}/health/readiness", baseUrl, actuatorPath);
        log.info("Actuator info       : {}{}/info", baseUrl, actuatorPath);
        log.info("============================================================");
    }

    private String normalizePath(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String path = value.trim();
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        if (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }
}
