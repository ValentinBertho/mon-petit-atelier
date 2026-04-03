package com.monpetitatelier.exception;

/**
 * Exception levée lors d'un échec d'envoi d'email.
 * httpStatus = 0 pour les erreurs réseau/inattendues.
 * httpStatus >= 400 pour les erreurs HTTP Resend.
 * isPermanent() retourne true pour les erreurs 4xx (hors 429) qui ne se résoudront jamais par retry.
 */
public class EmailSendException extends RuntimeException {

    private final int httpStatus;

    public EmailSendException(int httpStatus, String message) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    /** 4xx sauf 429 (rate limit) = erreur permanente, inutile de réessayer. */
    public boolean isPermanent() {
        return httpStatus >= 400 && httpStatus < 500 && httpStatus != 429;
    }
}
