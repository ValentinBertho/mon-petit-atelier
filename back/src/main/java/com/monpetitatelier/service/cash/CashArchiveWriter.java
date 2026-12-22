package com.monpetitatelier.service.cash;

import com.fasterxml.jackson.databind.JsonNode;
import com.monpetitatelier.entity.CashRecord;
import com.monpetitatelier.entity.Garage;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Archive d'une période : trois tableaux CSV et une notice en français, lisibles sans l'application
 * (format ouvert exigé par l'administration).
 */
final class CashArchiveWriter {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private CashArchiveWriter() {
    }

    static CashArchive write(Garage garage, LocalDate from, LocalDate to, List<CashRecord> selected,
                             List<CashRecord> all, List<String> issues) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            add(zip, "LISEZ-MOI.txt", notice(garage, from, to, selected.size(), issues));
            add(zip, "operations.csv", operations(selected));
            add(zip, "lignes-de-facture.csv", invoiceLines(selected));
            add(zip, "totaux.csv", totals(selected, all));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        byte[] content = out.toByteArray();
        return new CashArchive("encaissements-" + from + "-au-" + to + ".zip", content, CashEntry.sha256(content));
    }

    private static void add(ZipOutputStream zip, String name, String text) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        // BOM : sans lui, Excel affiche mal les accents d'un CSV en UTF-8.
        zip.write(("\uFEFF" + text).getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String operations(List<CashRecord> records) {
        StringBuilder csv = new StringBuilder(row("Ligne", "Type", "Enregistree le", "Date operation", "Facture",
                "Total HT", "TVA", "Total TTC", "Reglement", "Mode", "Motif annulation", "Reprise",
                "Empreinte precedente", "Empreinte", "Contenu"));
        for (CashRecord record : records) {
            JsonNode c = CashEntry.read(record);
            boolean sale = record.getType().isSale();
            csv.append(row(String.valueOf(record.getSequenceNo()), record.getType().name(),
                    c.path("enregistreLe").asText(), record.getOperationDate().toString(),
                    c.path(sale ? "numero" : "facture").asText(),
                    sale ? decimal(c.path("totalHt").asText()) : "", sale ? decimal(c.path("totalTva").asText()) : "",
                    sale ? decimal(c.path("totalTtc").asText()) : "", sale ? "" : decimal(c.path("montant").asText()),
                    c.path("mode").isTextual() ? c.path("mode").asText() : "", c.path("motif").asText(""),
                    c.path("reprise").asBoolean() ? "oui" : "",
                    record.getPreviousHash(), record.getHash(), record.getContent()));
        }
        return csv.toString();
    }

    private static String invoiceLines(List<CashRecord> records) {
        StringBuilder csv = new StringBuilder(row("Facture", "Date", "Libelle", "Quantite", "Prix HT", "Taux TVA",
                "Total HT", "Total TTC"));
        for (CashRecord record : records) {
            if (!record.getType().isSale()) continue;
            JsonNode c = CashEntry.read(record);
            for (JsonNode line : c.path("lignes")) {
                csv.append(row(c.path("numero").asText(), record.getOperationDate().toString(), line.path("libelle").asText(),
                        decimal(line.path("quantite").asText()), decimal(line.path("prixHt").asText()),
                        decimal(line.path("tauxTva").asText()), decimal(line.path("totalHt").asText()),
                        decimal(line.path("totalTtc").asText())));
            }
        }
        return csv.toString();
    }

    private static String totals(List<CashRecord> selected, List<CashRecord> all) {
        StringBuilder csv = new StringBuilder(row("Periode", "Factures", "Avoirs", "CA HT", "TVA", "CA TTC",
                "Reglements", "Annulations", "Encaisse"));
        grouped(selected, r -> r.getOperationDate().toString()).forEach((day, records) -> csv.append(totalRow("Jour " + day, records)));
        grouped(selected, r -> r.getOperationDate().toString().substring(0, 7))
                .forEach((month, records) -> csv.append(totalRow("Mois " + month, records)));
        csv.append(totalRow("Total de la periode", selected));
        csv.append(totalRow("Cumul depuis l'ouverture du journal", all));
        csv.append(row()).append(row("Mode de reglement", "Encaisse sur la periode"));
        CashTotals.of(selected).collectedByMethod()
                .forEach((method, amount) -> csv.append(row(method, decimal(CashEntry.amount(amount)))));
        return csv.toString();
    }

    private static Map<String, List<CashRecord>> grouped(List<CashRecord> records, Function<CashRecord, String> key) {
        return records.stream().collect(Collectors.groupingBy(key, TreeMap::new, Collectors.toList()));
    }

    private static String totalRow(String label, List<CashRecord> records) {
        CashTotals t = CashTotals.of(records);
        return row(label, String.valueOf(t.invoices()), String.valueOf(t.creditNotes()),
                decimal(CashEntry.amount(t.salesHt())), decimal(CashEntry.amount(t.salesTva())),
                decimal(CashEntry.amount(t.salesTtc())), String.valueOf(t.payments()), String.valueOf(t.reversals()),
                decimal(CashEntry.amount(t.collected())));
    }

    private static String notice(Garage garage, LocalDate from, LocalDate to, int count, List<String> issues) {
        String fictitious = garage.isDemo() ? "ATELIER D'ESSAI : TOUTES CES DONNÉES SONT FICTIVES.\n\n" : "";
        String check = issues.isEmpty()
                ? "Aucune anomalie : le journal est complet et ses empreintes concordent."
                : "ANOMALIES RELEVÉES :\n- " + String.join("\n- ", issues);
        return """
                ARCHIVE DES ENCAISSEMENTS
                %sAtelier : %s
                SIRET : %s
                Période : du %s au %s
                Opérations : %d
                Archive produite le : %s
                Logiciel : Mon Petit Atelier, module d'encaissement version %s

                À QUOI SERT CE FICHIER
                Il réunit les factures, avoirs et règlements de la période, tels qu'ils ont été
                enregistrés. À conserver 6 ans et à remettre à l'administration en cas de contrôle
                (article 286, I-3° bis du code général des impôts).

                CONTENU
                operations.csv : une ligne par facture émise (INVOICE), avoir (CREDIT_NOTE), règlement
                  (PAYMENT) ou annulation d'un règlement (PAYMENT_REVERSAL, montant négatif).
                  « Reprise » = opération antérieure à l'ouverture du journal.
                lignes-de-facture.csv : le détail des factures et avoirs.
                totaux.csv : totaux par jour, par mois, de la période, puis cumul depuis l'ouverture.
                Texte UTF-8, séparateur point-virgule, décimales à la virgule.

                VÉRIFIER QU'UNE LIGNE N'A PAS ÉTÉ MODIFIÉE
                « Empreinte » est le SHA-256, en hexadécimal, du texte UTF-8 :
                  Ligne|Type|Contenu|Empreinte precedente
                Chaque ligne dépend ainsi de la précédente. L'empreinte de ce fichier est inscrite au
                journal de l'atelier : Paramètres > Encaissements.

                CONTRÔLE À LA DATE DE L'ARCHIVE
                %s
                """.formatted(fictitious, garage.getName(), garage.getSiret() != null ? garage.getSiret() : "non renseigné",
                from.format(DAY), to.format(DAY), count,
                OffsetDateTime.now(ZoneId.of("Europe/Paris")).truncatedTo(ChronoUnit.SECONDS),
                CashJournalService.MODULE_VERSION, check);
    }

    private static String decimal(String amount) {
        return amount.replace('.', ',');
    }

    private static String row(String... cells) {
        return java.util.Arrays.stream(cells)
                .map(cell -> cell.matches("[^;\"\\r\\n]*") ? cell : "\"" + cell.replace("\"", "\"\"") + "\"")
                .collect(Collectors.joining(";")) + "\r\n";
    }
}
