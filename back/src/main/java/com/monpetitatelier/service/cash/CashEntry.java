package com.monpetitatelier.service.cash;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.monpetitatelier.entity.CashRecord;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoiceLine;
import com.monpetitatelier.entity.InvoicePayment;
import com.monpetitatelier.entity.enums.CashRecordType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Contenu et empreinte d'une ligne du journal des encaissements. Les montants y sont écrits en texte,
 * à deux décimales, pour que la même opération donne toujours le même contenu. Aucun nom de client.
 */
final class CashEntry {

    /** Empreinte précédente de la toute première ligne. */
    static final String GENESIS = "0".repeat(64);

    private static final ObjectMapper JSON = new ObjectMapper();

    private CashEntry() {
    }

    static Map<String, Object> ofInvoice(Invoice invoice) {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("numero", invoice.getInvoiceNumber());
        content.put("date", String.valueOf(invoice.getIssueDate()));
        content.put("totalHt", amount(invoice.getTotalHt()));
        content.put("totalTva", amount(invoice.getTotalTva()));
        content.put("totalTtc", amount(invoice.getTotalTtc()));
        List<Map<String, Object>> lines = (invoice.getLines() == null ? List.<InvoiceLine>of() : invoice.getLines()).stream()
                .map(CashEntry::ofLine)
                // La base ne garantit pas l'ordre des lignes : on le fixe pour pouvoir comparer.
                .sorted(Comparator.comparing(Object::toString))
                .toList();
        content.put("lignes", lines);
        return content;
    }

    private static Map<String, Object> ofLine(InvoiceLine line) {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("libelle", line.getDescription());
        content.put("quantite", amount(line.getQuantity()));
        content.put("prixHt", amount(line.getUnitPriceHt()));
        content.put("tauxTva", amount(line.getTvaRate()));
        content.put("totalHt", amount(line.getTotalHt()));
        content.put("totalTtc", amount(line.getTotalTtc()));
        return content;
    }

    static Map<String, Object> ofPayment(InvoicePayment payment) {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("facture", payment.getInvoice().getInvoiceNumber());
        content.put("date", String.valueOf(payment.getPaymentDate()));
        content.put("montant", amount(payment.getAmount()));
        content.put("mode", payment.getPaymentMethod() != null ? payment.getPaymentMethod().name() : null);
        if (payment.getReversalOf() != null) {
            content.put("annule", payment.getReversalOf().getId().toString());
            content.put("motif", payment.getNote());
        }
        return content;
    }

    static String amount(BigDecimal value) {
        return (value != null ? value : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    static String write(Map<String, Object> content) {
        try {
            return JSON.writeValueAsString(content);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Contenu du journal illisible", e);
        }
    }

    /** Un contenu altéré peut ne plus être lisible : l'appelant doit pouvoir le signaler sans échouer. */
    static JsonNode read(CashRecord record) {
        try {
            JsonNode node = JSON.readTree(record.getContent());
            return node != null ? node : JSON.createObjectNode();
        } catch (JsonProcessingException e) {
            return JSON.createObjectNode();
        }
    }

    static BigDecimal decimal(JsonNode node, String field) {
        try {
            return new BigDecimal(node.path(field).asText("0"));
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    /** Vrai si l'opération en base est encore celle qui a été écrite au journal. */
    static boolean matches(CashRecord record, Map<String, Object> current) {
        JsonNode written = read(record);
        JsonNode expected = JSON.valueToTree(current);
        for (String field : current.keySet()) {
            if (!expected.get(field).equals(written.path(field))) return false;
        }
        return true;
    }

    static String hash(long sequence, CashRecordType type, String content, String previousHash) {
        return sha256((sequence + "|" + type.name() + "|" + content + "|" + previousHash).getBytes(StandardCharsets.UTF_8));
    }

    static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
