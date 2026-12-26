package com.monpetitatelier.exception;

import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.catalina.connector.ClientAbortException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /** Compte les réponses 500 pour le cockpit de l'admin. Absent dans les tests unitaires. */
    private com.monpetitatelier.service.admin.ServerErrorRecorder serverErrorRecorder;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setServerErrorRecorder(com.monpetitatelier.service.admin.ServerErrorRecorder recorder) {
        this.serverErrorRecorder = recorder;
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleResourceNotFoundException(
            ResourceNotFoundException ex, WebRequest request) {
        log.warn("[NOT_FOUND] {} | path={}", ex.getMessage(), extractPath(request));
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequestException(
            BadRequestException ex, WebRequest request) {
        log.warn("[BAD_REQUEST] {} | path={}", ex.getMessage(), extractPath(request));
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<Map<String, Object>> handleConflictException(
            ConflictException ex, WebRequest request) {
        log.warn("[CONFLICT] {} | path={}", ex.getMessage(), extractPath(request));
        return error(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    @ExceptionHandler(SlotNotAvailableException.class)
    public ResponseEntity<Map<String, Object>> handleSlotNotAvailableException(
            SlotNotAvailableException ex, WebRequest request) {
        log.warn("[SLOT_UNAVAILABLE] {} | path={}", ex.getMessage(), extractPath(request));
        return error(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    @ExceptionHandler(BookingExpiredException.class)
    public ResponseEntity<Map<String, Object>> handleBookingExpiredException(
            BookingExpiredException ex, WebRequest request) {
        log.warn("[BOOKING_EXPIRED] {} | path={}", ex.getMessage(), extractPath(request));
        return error(HttpStatus.GONE, ex.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleMethodArgumentNotValidException(
            MethodArgumentNotValidException ex, WebRequest request) {
        Map<String, Object> body = buildErrorBody(HttpStatus.BAD_REQUEST, "Validation failed", request);
        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e ->
                fieldErrors.put(e.getField(), e.getDefaultMessage()));
        body.put("fieldErrors", fieldErrors);
        log.warn("[VALIDATION_FAILED] fields={} | path={}", fieldErrors.keySet(), extractPath(request));
        return new ResponseEntity<>(body, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgumentException(
            IllegalArgumentException ex, WebRequest request) {
        log.warn("[BAD_ARGUMENT] {} | path={}", ex.getMessage(), extractPath(request));
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalStateException(
            IllegalStateException ex, WebRequest request) {
        log.warn("[INVALID_STATE] {} | path={}", ex.getMessage(), extractPath(request));
        return error(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrityViolationException(
            DataIntegrityViolationException ex, WebRequest request) {
        log.warn("[DATA_INTEGRITY] {} | path={}", ex.getMostSpecificCause().getMessage(), extractPath(request));
        return error(HttpStatus.CONFLICT, "Cette opération viole une contrainte d'intégrité des données.", request);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> handleOptimisticLockingFailureException(
            ObjectOptimisticLockingFailureException ex, WebRequest request) {
        log.warn("[OPTIMISTIC_LOCK] {} | path={}", ex.getMessage(), extractPath(request));
        return error(HttpStatus.CONFLICT, "Conflit de modification concurrent. Veuillez réessayer.", request);
    }

    @ExceptionHandler(ModuleNotEnabledException.class)
    public ResponseEntity<Map<String, Object>> handleModuleNotEnabledException(
            ModuleNotEnabledException ex, WebRequest request) {
        log.warn("[MODULE_DISABLED] {} | path={}", ex.getMessage(), extractPath(request));
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDeniedException(
            AccessDeniedException ex, WebRequest request) {
        log.warn("[ACCESS_DENIED] {} | path={}", ex.getMessage(), extractPath(request));
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), request);
    }

    /**
     * Échec d'authentification (mot de passe faux, compte inconnu ou désactivé). Le même message
     * pour tous les cas : distinguer un compte désactivé révélerait qu'il existe. Ces exceptions
     * tombaient auparavant dans le gestionnaire générique et répondaient 500.
     */
    @ExceptionHandler(TooManyLoginAttemptsException.class)
    public ResponseEntity<Map<String, Object>> handleTooManyLoginAttempts(
            TooManyLoginAttemptsException ex, WebRequest request) {
        log.warn("[AUTH_LOCKED] path={}", extractPath(request));
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(ex.getRetryAfterSeconds()))
                .body(buildErrorBody(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), request));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, Object>> handleAuthenticationException(
            AuthenticationException ex, WebRequest request) {
        log.warn("[AUTH_FAILED] {} | path={}", ex.getClass().getSimpleName(), extractPath(request));
        return error(HttpStatus.UNAUTHORIZED, "Email ou mot de passe incorrect", request);
    }

    /**
     * Erreurs de requête levées par Spring avant le contrôleur : route ou fichier inconnu, méthode
     * HTTP non prise en charge, paramètre manquant, fichier trop gros. Elles tombaient dans le
     * gestionnaire générique et répondaient 500, ce qui faisait passer une simple faute de frappe
     * dans une URL pour une panne du serveur.
     */
    @ExceptionHandler({
            NoResourceFoundException.class,
            HttpRequestMethodNotSupportedException.class,
            HttpMediaTypeNotSupportedException.class,
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class,
            MaxUploadSizeExceededException.class
    })
    public ResponseEntity<Map<String, Object>> handleRequestError(Exception ex, WebRequest request) {
        HttpStatus status = HttpStatus.valueOf(((ErrorResponse) ex).getStatusCode().value());
        log.warn("[REQUEST_ERROR] {} {} | path={}", status.value(), ex.getClass().getSimpleName(),
                extractPath(request));
        String message = switch (status) {
            case NOT_FOUND -> "Ressource introuvable";
            case METHOD_NOT_ALLOWED -> "Méthode non autorisée";
            case PAYLOAD_TOO_LARGE -> "Fichier trop volumineux";
            case UNSUPPORTED_MEDIA_TYPE -> "Format de requête non pris en charge";
            default -> "Requête invalide";
        };
        return error(status, message, request);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<Map<String, Object>> handleUnreadableRequest(Exception ex, WebRequest request) {
        log.warn("[BAD_REQUEST] {} | path={}", ex.getClass().getSimpleName(), extractPath(request));
        return error(HttpStatus.BAD_REQUEST, "Requête invalide", request);
    }

    /**
     * La personne a quitté la page avant la fin de la réponse : il n'y a plus personne à qui répondre, et
     * ce n'est pas une panne. Compté comme une erreur 500, ce départ pouvait déclencher une fausse alerte.
     */
    @ExceptionHandler(ClientAbortException.class)
    public void handleClientAbort(ClientAbortException ex, HttpServletResponse response) {
        log.debug("[CLIENT_ABORT] {}", ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleException(Exception ex, WebRequest request) {
        String correlationId = UUID.randomUUID().toString();
        log.error("[UNHANDLED_ERROR] correlationId={} path={} error={}",
                correlationId, extractPath(request), ex.getMessage(), ex);
        Map<String, Object> body = buildErrorBody(HttpStatus.INTERNAL_SERVER_ERROR,
                "Une erreur inattendue s'est produite.", request);
        body.put("correlationId", correlationId);
        recordServerError(ex, request, correlationId);
        return new ResponseEntity<>(body, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message, WebRequest request) {
        return new ResponseEntity<>(buildErrorBody(status, message, request), status);
    }

    private Map<String, Object> buildErrorBody(HttpStatus status, String message, WebRequest request) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        body.put("path", extractPath(request));
        return body;
    }

    private String extractPath(WebRequest request) {
        return request.getDescription(false).replace("uri=", "");
    }

    private void recordServerError(Exception ex, WebRequest request, String correlationId) {
        if (serverErrorRecorder == null) return;
        if (request instanceof org.springframework.web.context.request.ServletWebRequest servlet) {
            jakarta.servlet.http.HttpServletRequest http = servlet.getRequest();
            serverErrorRecorder.record(500, http.getMethod(),
                    com.monpetitatelier.util.RouteTemplate.of(http), ex, correlationId);
        } else {
            serverErrorRecorder.record(500, null, null, ex, correlationId);
        }
    }
}
