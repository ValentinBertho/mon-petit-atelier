package com.monpetitatelier.service.clientimport;

import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.util.SpreadsheetReader.Row;
import com.monpetitatelier.util.SpreadsheetReader.Sheet;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Le tableau des clients trouvé dans le fichier : ses colonnes, ce qu'elles contiennent, ses lignes. */
record ImportTable(String sheetName, boolean hasTitles, List<Column> columns, List<Row> rows) {

    static final int MAX_ROWS = 5_000;
    /** Titres cherchés dans les premières lignes : un export commence souvent par un nom d'atelier ou une date. */
    private static final int TITLE_SEARCH_ROWS = 15;
    private static final int SAMPLE_ROWS = 50;

    static final Pattern EMAIL = Pattern.compile("[^\\s@;,<>]+@[^\\s@;,<>]+\\.[A-Za-z]{2,}");
    private static final Pattern PHONE = Pattern.compile("(\\+33|0033|0)?\\s*[1-9]([ .-]?\\d{2}){4}");
    private static final Pattern PLATE = Pattern.compile("(?i)[A-Z]{2}[ -]?\\d{3}[ -]?[A-Z]{2}");

    record Column(int index, String title, String example, ImportField field) {}

    /**
     * @param fields champ choisi pour chaque colonne ({@code null} : colonne ignorée), ou {@code null}
     *               pour laisser le programme reconnaître les colonnes
     */
    static ImportTable find(List<Sheet> sheets, List<ImportField> fields) {
        Sheet best = null;
        int bestTitleRow = -1;
        int bestScore = -1;
        for (Sheet sheet : sheets) {
            for (int i = 0; i < Math.min(TITLE_SEARCH_ROWS, sheet.rows().size()); i++) {
                int score = (int) sheet.rows().get(i).cells().stream()
                        .map(ImportField::fromTitle).filter(f -> f != null).distinct().count();
                if (score > bestScore) {
                    best = sheet;
                    bestTitleRow = i;
                    bestScore = score;
                }
            }
        }
        if (best == null) throw new BadRequestException("Aucune ligne trouvée dans ce fichier.");

        // Une seule colonne reconnue peut être le hasard d'une cellule, sauf si le tableau n'a qu'une colonne.
        boolean recognised = bestScore >= 2
                || bestScore == 1 && best.rows().get(bestTitleRow).cells().stream().filter(c -> !c.isEmpty()).count() <= 2;
        boolean hasTitles = recognised || !looksLikeData(best.rows().get(0));
        int titleRow = recognised ? bestTitleRow : 0;
        List<Row> rows = hasTitles ? best.rows().subList(titleRow + 1, best.rows().size()) : best.rows();
        if (rows.isEmpty()) throw new BadRequestException("Aucune ligne de client trouvée sous les titres.");
        if (rows.size() > MAX_ROWS) {
            throw new BadRequestException("Ce fichier compte plus de 5 000 lignes. Coupez-le en plusieurs fichiers.");
        }
        List<String> titles = hasTitles ? best.rows().get(titleRow).cells() : List.of();
        return new ImportTable(sheets.size() > 1 ? best.name() : null, hasTitles, columns(titles, rows, fields), rows);
    }

    private static boolean looksLikeData(Row row) {
        return row.cells().stream().anyMatch(c -> EMAIL.matcher(c).matches() || PHONE.matcher(c).matches()
                || PLATE.matcher(c).matches());
    }

    private static List<Column> columns(List<String> titles, List<Row> rows, List<ImportField> fields) {
        int width = Math.max(titles.size(), rows.stream().mapToInt(r -> r.cells().size()).max().orElse(0));
        Set<ImportField> used = EnumSet.noneOf(ImportField.class);
        List<ImportField> guessed = new ArrayList<>();
        for (int i = 0; i < width; i++) {
            ImportField field = i < titles.size() ? ImportField.fromTitle(titles.get(i)) : null;
            guessed.add(field);
            if (field != null) used.add(field);
        }
        List<Column> columns = new ArrayList<>();
        for (int i = 0; i < width; i++) {
            int index = i;
            String example = rows.stream().map(r -> r.cell(index)).filter(c -> !c.isEmpty()).findFirst().orElse("");
            String title = i < titles.size() ? titles.get(i) : "";
            // Colonne sans titre ni valeur : rien à montrer.
            if (title.isEmpty() && example.isEmpty()) continue;
            ImportField field = guessed.get(i);
            if (fields != null) {
                field = i < fields.size() ? fields.get(i) : null;
            } else if (field == null) {
                field = guessFromContent(rows, i);
                if (field != null && !used.add(field)) field = null;
            }
            columns.add(new Column(i, title.isEmpty() ? "Colonne " + letter(i) : title, example, field));
        }
        return columns;
    }

    /** Titre absent ou inconnu : e-mails, plaques et téléphones se reconnaissent à leur forme. */
    private static ImportField guessFromContent(List<Row> rows, int column) {
        if (mostly(rows, column, c -> EMAIL.matcher(c).matches())) return ImportField.EMAIL;
        if (mostly(rows, column, c -> PLATE.matcher(c).matches())) return ImportField.PLATE;
        if (mostly(rows, column, c -> PHONE.matcher(c).matches())) return ImportField.PHONE;
        return null;
    }

    private static boolean mostly(List<Row> rows, int column, Predicate<String> test) {
        List<String> values = rows.stream().limit(SAMPLE_ROWS).map(r -> r.cell(column)).filter(c -> !c.isEmpty()).toList();
        return !values.isEmpty() && values.stream().filter(test).count() * 10 >= values.size() * 7L;
    }

    private static String letter(int index) {
        return index < 26 ? String.valueOf((char) ('A' + index))
                : "" + (char) ('A' + index / 26 - 1) + (char) ('A' + index % 26);
    }

    boolean has(ImportField... wanted) {
        return columns.stream().anyMatch(c -> c.field() != null && List.of(wanted).contains(c.field()));
    }

    /** Valeurs non vides d'une ligne pour ce champ, dans l'ordre des colonnes. */
    List<String> values(Row row, ImportField field) {
        return columns.stream().filter(c -> c.field() == field).map(c -> row.cell(c.index()))
                .filter(v -> !v.isEmpty()).toList();
    }

    String value(Row row, ImportField field) {
        return values(row, field).stream().findFirst().orElse(null);
    }

    String title(ImportField field) {
        return columns.stream().filter(c -> c.field() == field).map(Column::title).findFirst().orElse("");
    }
}
