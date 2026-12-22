package com.monpetitatelier.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Calcul monétaire unifié pour Devis / Factures / Ordres de réparation.
 *
 * Méthode d'arrondi LIGNE PAR LIGNE (admise fiscalement en France), appliquée partout pour
 * garantir des totaux identiques lors des conversions (devis → OR → facture) :
 *   - totalHt  = arrondi(prixUnitaireHT × quantité, 2)
 *   - tvaLigne = arrondi(totalHt × tauxTVA / 100, 2)
 *   - totalTtc = totalHt + tvaLigne
 * Les totaux du document sont la somme des valeurs de ligne déjà arrondies.
 */
public final class MoneyMath {

    private MoneyMath() {}

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** Total HT d'une ligne, arrondi à 2 décimales (HALF_UP). */
    public static BigDecimal lineHt(BigDecimal unitPriceHt, BigDecimal quantity) {
        if (unitPriceHt == null || quantity == null) return BigDecimal.ZERO;
        return unitPriceHt.multiply(quantity).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal lineHt(BigDecimal unitPriceHt, int quantity) {
        return lineHt(unitPriceHt, BigDecimal.valueOf(quantity));
    }

    /** Prix unitaire HT d'un prix saisi TTC, arrondi à 2 décimales. */
    public static BigDecimal htFromTtc(BigDecimal ttc, BigDecimal tvaRate) {
        if (ttc == null) return null;
        BigDecimal rate = tvaRate == null ? BigDecimal.ZERO : tvaRate;
        return ttc.multiply(HUNDRED).divide(HUNDRED.add(rate), 2, RoundingMode.HALF_UP);
    }

    /** Montant de TVA d'une ligne (à partir du HT déjà calculé), arrondi à 2 décimales. */
    public static BigDecimal lineTva(BigDecimal lineHt, BigDecimal tvaRate) {
        if (lineHt == null || tvaRate == null) return BigDecimal.ZERO;
        return lineHt.multiply(tvaRate).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    /** Total TTC d'une ligne = HT arrondi + TVA arrondie. */
    public static BigDecimal lineTtc(BigDecimal lineHt, BigDecimal tvaRate) {
        BigDecimal ht = lineHt == null ? BigDecimal.ZERO : lineHt;
        return ht.add(lineTva(ht, tvaRate));
    }
}
