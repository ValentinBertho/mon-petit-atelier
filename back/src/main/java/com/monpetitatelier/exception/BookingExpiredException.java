package com.monpetitatelier.exception;

/** Le code a expiré, ou la réservation n'est plus en attente : le client peut en redemander un (410). */
public class BookingExpiredException extends RuntimeException {

    public BookingExpiredException(String message) {
        super(message);
    }
}
