package com.monpetitatelier.dto.response;

/** Ce qu'est devenu l'e-mail demandé, pour que l'écran n'annonce pas un envoi qui n'a pas eu lieu. */
public enum EmailDelivery {
    SENT,
    /** Le client n'a pas d'adresse e-mail (ou s'est désinscrit, pour une facture). */
    NO_ADDRESS,
    /** L'envoi a échoué. */
    FAILED
}
