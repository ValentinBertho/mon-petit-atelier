package com.monpetitatelier.dto.response;

/**
 * Enrôlement d'une application d'authentification : le QR code à scanner, et le secret en clair
 * pour une saisie manuelle quand l'appareil photo n'est pas disponible.
 */
public record MfaSetupResponse(String otpauthUri, String qrCodeDataUrl, String secret) {
}
