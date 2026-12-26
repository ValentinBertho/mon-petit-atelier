package com.monpetitatelier.service.admin;

import com.monpetitatelier.entity.ServerError;
import com.monpetitatelier.repository.ServerErrorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enregistre une réponse 500 pour le cockpit. Dans sa propre transaction (la requête en erreur
 * a pu laisser la sienne en échec) et sans jamais lever : compter une erreur ne doit pas en
 * provoquer une autre.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ServerErrorRecorder {

    /** Méthode notée pour l'échec d'une tâche planifiée (relance, rappel) : il n'y a pas de requête HTTP. */
    public static final String TASK_METHOD = "TACHE";

    private final ServerErrorRepository repository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(int statusCode, String httpMethod, String route, Throwable error, String correlationId) {
        try {
            repository.save(ServerError.builder()
                    .statusCode(statusCode)
                    .httpMethod(httpMethod)
                    .route(route)
                    .exceptionType(error == null ? null : truncate(error.getClass().getSimpleName(), 120))
                    .correlationId(correlationId)
                    .build());
        } catch (Exception e) {
            log.warn("[SERVER_ERROR] Erreur non enregistrée : {}", e.getClass().getSimpleName());
        }
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
