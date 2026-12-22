package com.monpetitatelier.util;

import com.monpetitatelier.exception.BadRequestException;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Lit les cellules d'un fichier Excel (.xlsx) ou texte (.csv) comme du texte, sans dépendance.
 *
 * <p>Un .xlsx est une archive zip de fichiers XML : seules les valeurs sont lues, jamais les
 * formules, macros ou liens. La taille décompressée est bornée et les entités XML sont refusées.
 * Une date Excel arrive sous forme de nombre de jours, voir {@link #excelDate}.
 */
public final class SpreadsheetReader {

    /** Lignes lues au plus par feuille, titres compris. */
    public static final int MAX_ROWS = 5_020;
    private static final int MAX_COLUMNS = 80;
    private static final int MAX_CELL_LENGTH = 2_000;
    private static final long MAX_UNZIPPED_BYTES = 80L * 1024 * 1024;

    private static final String UNREADABLE =
            "Fichier illisible. Ouvrez-le dans Excel puis enregistrez-le en « Classeur Excel (.xlsx) ».";

    private SpreadsheetReader() {}

    public record Sheet(String name, List<Row> rows) {}

    /** Ligne non vide, avec son numéro dans le fichier. */
    public record Row(int number, List<String> cells) {
        public String cell(int index) {
            return index < cells.size() ? cells.get(index) : "";
        }
    }

    public static List<Sheet> read(byte[] content) {
        if (content.length == 0) {
            throw new BadRequestException("Le fichier est vide.");
        }
        if (startsWith(content, 'P', 'K')) return readXlsx(content);
        if (startsWith(content, 0xD0, 0xCF, 0x11, 0xE0)) {
            throw new BadRequestException("Ce fichier est à l'ancien format Excel (.xls) ou protégé par un mot de "
                    + "passe. Ouvrez-le puis enregistrez-le en « Classeur Excel (.xlsx) ».");
        }
        return List.of(new Sheet("", readCsv(decode(content))));
    }

    /** Date d'une cellule Excel : nombre de jours depuis le 30/12/1899. */
    public static java.time.LocalDate excelDate(double serial) {
        return java.time.LocalDate.of(1899, 12, 30).plusDays((long) serial);
    }

    private static boolean startsWith(byte[] content, int... signature) {
        if (content.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if ((content[i] & 0xFF) != signature[i]) return false;
        }
        return true;
    }

    // ── CSV ──────────────────────────────────────────────────────────────────

    private static String decode(byte[] content) {
        if (startsWith(content, 0xFF, 0xFE)) return new String(content, 2, content.length - 2, StandardCharsets.UTF_16LE);
        if (startsWith(content, 0xFE, 0xFF)) return new String(content, 2, content.length - 2, StandardCharsets.UTF_16BE);
        for (byte b : content) {
            if (b == 0) throw new BadRequestException("Format non reconnu. Choisissez un fichier Excel (.xlsx) ou CSV.");
        }
        int offset = startsWith(content, 0xEF, 0xBB, 0xBF) ? 3 : 0;
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .decode(ByteBuffer.wrap(content, offset, content.length - offset)).toString();
        } catch (CharacterCodingException notUtf8) {
            // « CSV (séparateur : point-virgule) » d'Excel sous Windows.
            return new String(content, Charset.forName("windows-1252"));
        }
    }

    private static List<Row> readCsv(String text) {
        char delimiter = guessDelimiter(text);
        List<Row> rows = new ArrayList<>();
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        int line = 1;
        for (int i = 0; i < text.length() && rows.size() < MAX_ROWS; i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c != '"') {
                    cell.append(c);
                } else if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = false;
                }
            } else if (c == '"' && cell.toString().isBlank()) {
                cell.setLength(0);
                quoted = true;
            } else if (c == delimiter) {
                addCell(cells, cell.toString());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                addCell(cells, cell.toString());
                cell.setLength(0);
                addRow(rows, line++, cells);
                cells = new ArrayList<>();
            } else {
                cell.append(c);
            }
        }
        if (rows.size() < MAX_ROWS) {
            addCell(cells, cell.toString());
            addRow(rows, line, cells);
        }
        return rows;
    }

    /** Séparateur le plus fréquent dans les premières lignes, hors guillemets. */
    private static char guessDelimiter(String text) {
        char[] candidates = {';', ',', '\t', '|'};
        int[] counts = new int[candidates.length];
        boolean quoted = false;
        for (int i = 0, lines = 0; i < text.length() && lines < 10; i++) {
            char c = text.charAt(i);
            if (c == '"') quoted = !quoted;
            if (quoted) continue;
            if (c == '\n') lines++;
            for (int k = 0; k < candidates.length; k++) {
                if (c == candidates[k]) counts[k]++;
            }
        }
        int best = 0;
        for (int k = 1; k < candidates.length; k++) {
            if (counts[k] > counts[best]) best = k;
        }
        return candidates[best];
    }

    // ── XLSX ─────────────────────────────────────────────────────────────────

    private static List<Sheet> readXlsx(byte[] content) {
        try {
            Map<String, byte[]> parts = unzip(content);
            byte[] workbook = parts.get("xl/workbook.xml");
            if (workbook == null) throw new BadRequestException(UNREADABLE);
            Map<String, String> targets = relationships(parts.get("xl/_rels/workbook.xml.rels"));
            List<String> shared = sharedStrings(parts.get("xl/sharedStrings.xml"));

            List<Sheet> sheets = new ArrayList<>();
            for (Map.Entry<String, String> sheet : visibleSheets(workbook).entrySet()) {
                String target = targets.get(sheet.getValue());
                byte[] part = target == null ? null
                        : parts.get(target.startsWith("/") ? target.substring(1) : "xl/" + target);
                if (part != null) sheets.add(new Sheet(sheet.getKey(), sheetRows(part, shared)));
            }
            if (sheets.isEmpty()) throw new BadRequestException(UNREADABLE);
            return sheets;
        } catch (IOException | XMLStreamException | IllegalArgumentException e) {
            throw new BadRequestException(UNREADABLE);
        }
    }

    private static Map<String, byte[]> unzip(byte[] content) throws IOException {
        Map<String, byte[]> parts = new HashMap<>();
        long total = 0;
        byte[] buffer = new byte[16 * 1024];
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                String name = entry.getName();
                boolean useful = name.equals("xl/workbook.xml") || name.equals("xl/_rels/workbook.xml.rels")
                        || name.equals("xl/sharedStrings.xml") || name.startsWith("xl/worksheets/") && name.endsWith(".xml");
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                for (int read; (read = zip.read(buffer)) != -1; ) {
                    total += read;
                    if (total > MAX_UNZIPPED_BYTES) {
                        throw new BadRequestException("Ce fichier est trop volumineux. Gardez seulement la feuille des clients.");
                    }
                    if (useful) out.write(buffer, 0, read);
                }
                if (useful) parts.put(name, out.toByteArray());
            }
        }
        return parts;
    }

    private static XMLStreamReader xml(byte[] part) throws XMLStreamException {
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        InputStream in = new ByteArrayInputStream(part);
        return factory.createXMLStreamReader(in);
    }

    private static Map<String, String> relationships(byte[] part) throws XMLStreamException {
        Map<String, String> targets = new HashMap<>();
        if (part == null) return targets;
        XMLStreamReader xml = xml(part);
        while (xml.hasNext()) {
            if (xml.next() == XMLStreamConstants.START_ELEMENT && xml.getLocalName().equals("Relationship")) {
                targets.put(xml.getAttributeValue(null, "Id"), xml.getAttributeValue(null, "Target"));
            }
        }
        return targets;
    }

    /** Nom de la feuille et identifiant de relation, dans l'ordre des onglets. */
    private static Map<String, String> visibleSheets(byte[] workbook) throws XMLStreamException {
        Map<String, String> sheets = new LinkedHashMap<>();
        XMLStreamReader xml = xml(workbook);
        while (xml.hasNext()) {
            if (xml.next() != XMLStreamConstants.START_ELEMENT || !xml.getLocalName().equals("sheet")) continue;
            String state = xml.getAttributeValue(null, "state");
            if (state != null && !state.equals("visible")) continue;
            for (int i = 0; i < xml.getAttributeCount(); i++) {
                if (xml.getAttributeLocalName(i).equals("id") && xml.getAttributeNamespace(i) != null
                        && !xml.getAttributeNamespace(i).isEmpty()) {
                    sheets.put(xml.getAttributeValue(null, "name"), xml.getAttributeValue(i));
                }
            }
        }
        return sheets;
    }

    private static List<String> sharedStrings(byte[] part) throws XMLStreamException {
        List<String> strings = new ArrayList<>();
        if (part == null) return strings;
        XMLStreamReader xml = xml(part);
        StringBuilder text = new StringBuilder();
        int phonetic = 0;
        while (xml.hasNext()) {
            int event = xml.next();
            if (event == XMLStreamConstants.START_ELEMENT) {
                switch (xml.getLocalName()) {
                    case "si" -> text.setLength(0);
                    case "rPh" -> phonetic++;
                    case "t" -> {
                        String value = xml.getElementText();
                        if (phonetic == 0) text.append(value);
                    }
                    default -> { }
                }
            } else if (event == XMLStreamConstants.END_ELEMENT) {
                if (xml.getLocalName().equals("si")) strings.add(text.toString());
                if (xml.getLocalName().equals("rPh")) phonetic--;
            }
        }
        return strings;
    }

    private static List<Row> sheetRows(byte[] part, List<String> shared) throws XMLStreamException {
        List<Row> rows = new ArrayList<>();
        XMLStreamReader xml = xml(part);
        List<String> cells = new ArrayList<>();
        int rowNumber = 0;
        int column = -1;
        String type = null;
        StringBuilder value = new StringBuilder();
        while (xml.hasNext() && rows.size() < MAX_ROWS) {
            int event = xml.next();
            if (event == XMLStreamConstants.START_ELEMENT) {
                switch (xml.getLocalName()) {
                    case "row" -> {
                        String number = xml.getAttributeValue(null, "r");
                        rowNumber = number != null ? Integer.parseInt(number) : rowNumber + 1;
                        cells = new ArrayList<>();
                        column = -1;
                    }
                    case "c" -> {
                        String reference = xml.getAttributeValue(null, "r");
                        column = reference != null ? columnIndex(reference) : column + 1;
                        type = xml.getAttributeValue(null, "t");
                        value.setLength(0);
                    }
                    case "v", "t" -> value.append(xml.getElementText());
                    default -> { }
                }
            } else if (event == XMLStreamConstants.END_ELEMENT) {
                if (xml.getLocalName().equals("c") && column < MAX_COLUMNS) {
                    while (cells.size() < column) cells.add("");
                    addCell(cells, cellText(type, value.toString(), shared));
                } else if (xml.getLocalName().equals("row")) {
                    addRow(rows, rowNumber, cells);
                }
            }
        }
        return rows;
    }

    /** « AB12 » donne 27 (A = 0). */
    private static int columnIndex(String reference) {
        int index = 0;
        for (int i = 0; i < reference.length() && Character.isLetter(reference.charAt(i)) && index < 100_000; i++) {
            index = index * 26 + (Character.toUpperCase(reference.charAt(i)) - 'A' + 1);
        }
        return index - 1;
    }

    private static String cellText(String type, String raw, List<String> shared) {
        if (raw.isEmpty()) return "";
        if ("s".equals(type)) {
            int index = Integer.parseInt(raw.trim());
            return index >= 0 && index < shared.size() ? shared.get(index) : "";
        }
        if ("e".equals(type)) return "";
        if (type != null && !type.equals("n")) return raw;
        // 6.12345678E8 : un téléphone saisi comme un nombre.
        BigDecimal number = new BigDecimal(raw.trim());
        if (Math.abs((long) number.precision() - number.scale()) > 30) return raw;
        return number.signum() == 0 ? "0" : number.stripTrailingZeros().toPlainString();
    }

    private static void addCell(List<String> cells, String value) {
        if (cells.size() >= MAX_COLUMNS) return;
        String clean = value.replace('\u00A0', ' ').replace('\u202F', ' ').strip();
        cells.add(clean.length() > MAX_CELL_LENGTH ? clean.substring(0, MAX_CELL_LENGTH) : clean);
    }

    private static void addRow(List<Row> rows, int number, List<String> cells) {
        if (cells.stream().anyMatch(c -> !c.isEmpty())) rows.add(new Row(number, List.copyOf(cells)));
    }
}
