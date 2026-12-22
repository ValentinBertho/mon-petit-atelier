package com.monpetitatelier.dto.response;

import java.util.UUID;

/**
 * Document ouvert au comptoir.
 *
 * @param alreadyOpen vrai si le rendez-vous avait déjà un ordre de réparation : c'est lui qui est renvoyé
 */
public record CounterIntakeResponse(String documentType, UUID documentId, boolean alreadyOpen) {
}
