package com.monpetitatelier.config;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/** Utilisé après chaque chargement de données qui posent leurs numéros de documents en dur. */
@Component
@RequiredArgsConstructor
public class DocumentSequenceSync {

    private final JdbcTemplate jdbcTemplate;

    /**
     * Aligne les compteurs de numérotation sur les numéros posés par le seed.
     *
     * <p>Le seed écrit ses numéros en dur, sans passer par {@code invoice_sequences},
     * {@code quote_sequences} ni {@code repair_order_sequences}. Le premier document créé à la main
     * le même mois (factures) ou le même jour (devis, OR) repartait donc de 0001 et tombait sur un
     * numéro déjà pris : 409 en pleine démonstration. Chaque compteur reprend le plus grand numéro
     * existant pour sa période.
     */
    public void syncAll() {
        java.util.regex.Pattern invoicePattern = java.util.regex.Pattern.compile("^(FA|AV)-(\\d{6})-(\\d+)$");
        Map<String, Integer> invoiceMax = new HashMap<>();
        jdbcTemplate.query("SELECT garage_id, invoice_number FROM invoices WHERE invoice_number IS NOT NULL", rs -> {
            java.util.regex.Matcher m = invoicePattern.matcher(rs.getString("invoice_number"));
            if (m.matches()) {
                invoiceMax.merge(rs.getString("garage_id") + "|" + m.group(2) + "|" + m.group(1),
                        Integer.parseInt(m.group(3)), Math::max);
            }
        });
        invoiceMax.forEach((key, max) -> {
            String[] k = key.split("\\|");
            jdbcTemplate.update("INSERT INTO invoice_sequences (garage_id, year_month, prefix, next_val) "
                            + "VALUES (?, ?, ?, ?) ON CONFLICT (garage_id, year_month, prefix) "
                            + "DO UPDATE SET next_val = GREATEST(invoice_sequences.next_val, EXCLUDED.next_val)",
                    java.util.UUID.fromString(k[0]), k[1], k[2], max);
        });

        syncDailySequence("quotes", "quote_number", "DEV", "quote_sequences");
        syncDailySequence("repair_orders", "order_number", "OR", "repair_order_sequences");
    }

    private void syncDailySequence(String table, String column, String prefix, String sequenceTable) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("^" + prefix + "-(\\d{8})-(\\d+)$");
        Map<String, Integer> max = new HashMap<>();
        jdbcTemplate.query("SELECT garage_id, " + column + " AS number FROM " + table
                + " WHERE " + column + " IS NOT NULL", rs -> {
            java.util.regex.Matcher m = pattern.matcher(rs.getString("number"));
            if (m.matches()) {
                max.merge(rs.getString("garage_id") + "|" + m.group(1), Integer.parseInt(m.group(2)), Math::max);
            }
        });
        max.forEach((key, value) -> {
            String[] k = key.split("\\|");
            jdbcTemplate.update("INSERT INTO " + sequenceTable + " (garage_id, date_key, next_val) VALUES (?, ?, ?) "
                            + "ON CONFLICT (garage_id, date_key) "
                            + "DO UPDATE SET next_val = GREATEST(" + sequenceTable + ".next_val, EXCLUDED.next_val)",
                    java.util.UUID.fromString(k[0]), k[1], value);
        });
    }
}
