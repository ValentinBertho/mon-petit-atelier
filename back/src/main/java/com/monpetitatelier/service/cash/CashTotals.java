package com.monpetitatelier.service.cash;

import com.fasterxml.jackson.databind.JsonNode;
import com.monpetitatelier.entity.CashRecord;
import com.monpetitatelier.entity.enums.CashRecordType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Chiffre d'affaires et encaissements d'un ensemble de lignes du journal, avoirs et annulations
 * déduits. {@code collectedByMethod} : clé = mode de règlement, {@code INCONNU} pour les anciens
 * règlements enregistrés sans mode.
 */
public record CashTotals(int invoices, int creditNotes, BigDecimal salesHt, BigDecimal salesTva, BigDecimal salesTtc,
                         int payments, int reversals, BigDecimal collected, Map<String, BigDecimal> collectedByMethod) {

    static CashTotals of(List<CashRecord> records) {
        int invoices = 0, creditNotes = 0, payments = 0, reversals = 0;
        BigDecimal ht = BigDecimal.ZERO, tva = BigDecimal.ZERO, ttc = BigDecimal.ZERO, collected = BigDecimal.ZERO;
        Map<String, BigDecimal> byMethod = new TreeMap<>();
        for (CashRecord record : records) {
            JsonNode content = CashEntry.read(record);
            if (record.getType().isSale()) {
                if (record.getType() == CashRecordType.CREDIT_NOTE) creditNotes++;
                else invoices++;
                ht = ht.add(CashEntry.decimal(content, "totalHt"));
                tva = tva.add(CashEntry.decimal(content, "totalTva"));
                ttc = ttc.add(CashEntry.decimal(content, "totalTtc"));
            } else if (record.getType().isPayment()) {
                if (record.getType() == CashRecordType.PAYMENT_REVERSAL) reversals++;
                else payments++;
                BigDecimal amount = CashEntry.decimal(content, "montant");
                collected = collected.add(amount);
                byMethod.merge(content.path("mode").isTextual() ? content.path("mode").asText() : "INCONNU", amount, BigDecimal::add);
            }
        }
        return new CashTotals(invoices, creditNotes, ht, tva, ttc, payments, reversals, collected, byMethod);
    }
}
