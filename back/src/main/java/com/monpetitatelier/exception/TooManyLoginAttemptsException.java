package com.monpetitatelier.exception;

import lombok.Getter;

/** Connexion refusée sans examen du mot de passe : le compte est verrouillé temporairement. */
@Getter
public class TooManyLoginAttemptsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyLoginAttemptsException(long retryAfterSeconds) {
        super("Trop de tentatives de connexion. Réessayez dans quelques minutes.");
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
