package com.monpetitatelier.service.cash;

/** Fichier d'archive prêt à télécharger, avec son empreinte. */
public record CashArchive(String fileName, byte[] content, String sha256) {
}
