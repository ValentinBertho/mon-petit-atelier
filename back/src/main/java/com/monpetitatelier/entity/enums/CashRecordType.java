package com.monpetitatelier.entity.enums;

/** Nature d'une ligne du journal des encaissements. */
public enum CashRecordType {
    /** Ouverture du journal : ce qui suit immédiatement reprend l'existant. */
    OPENING,
    INVOICE,
    CREDIT_NOTE,
    PAYMENT,
    /** Annulation d'un règlement saisi par erreur : montant opposé à celui de l'original. */
    PAYMENT_REVERSAL,
    /** Archive produite : période, empreinte du fichier. */
    ARCHIVE;

    public boolean isSale() {
        return this == INVOICE || this == CREDIT_NOTE;
    }

    public boolean isPayment() {
        return this == PAYMENT || this == PAYMENT_REVERSAL;
    }
}
