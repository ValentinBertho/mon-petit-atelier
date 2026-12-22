package com.monpetitatelier.service.clientimport;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.entity.enums.VehicleType;
import com.monpetitatelier.service.ClientLookupService;
import com.monpetitatelier.util.SpreadsheetReader;
import com.monpetitatelier.util.SpreadsheetReader.Row;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Transforme une ligne du fichier en client et véhicule. Une valeur inutilisable est écartée et signalée. */
final class RowReader {

    private static final Pattern LEGAL_FORM = Pattern.compile(
            "(?<!\\p{L})(SARL|EURL|SASU?|SA|SCI|SNC|SCP|SELARL|EARL|GAEC|SCEA|S\\.A\\.R\\.L\\.?|(?i:Ets|[ÉE]tablissements|Association|Mairie|Soci[ée]t[ée]))(?!\\p{L})");
    private static final Pattern CIVILITY = Pattern.compile(
            "(?i)^(m\\.? et mme|mr et mme|mme|madame|mlle|mademoiselle|monsieur|mr|m)(\\.\\s*|\\s+)(?=\\S)");
    private static final Pattern CURRENT_PLATE = Pattern.compile("(?i)(?<![A-Z0-9])([A-Z]{2})[ -]?(\\d{3})[ -]?([A-Z]{2})(?![A-Z0-9])");
    private static final Pattern OLD_PLATE = Pattern.compile("(?i)(?<![A-Z0-9])(\\d{1,4})[ -]?([A-Z]{2,3})[ -]?(\\d{2}|2[AB])(?![A-Z0-9])");
    private static final Pattern DAY_FIRST = Pattern.compile("(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{4}|\\d{2})(\\D.*)?");
    private static final Pattern YEAR_FIRST = Pattern.compile("(\\d{4})-(\\d{1,2})-(\\d{1,2})(\\D.*)?");
    private static final Pattern YEAR = Pattern.compile("(19|20)\\d{2}");
    private static final List<String> TWO_WORD_BRANDS = List.of("alfa romeo", "aston martin", "land rover",
            "moto guzzi", "royal enfield", "harley davidson", "santa cruz", "moustache bikes");

    private final ImportTable table;
    private final Garage garage;
    private final boolean lastNameFirst;

    RowReader(ImportTable table, Garage garage) {
        this.table = table;
        this.garage = garage;
        this.lastNameFirst = ClientLookupService.fold(table.title(ImportField.FULL_NAME)).startsWith("nom") && ClientLookupService
                .fold(table.title(ImportField.FULL_NAME)).contains("prenom");
    }

    /** Client de la ligne, sans identifiant ni atelier ; {@code null} si aucun nom n'est donné. */
    Client client(Row row, Consumer<String> notice) {
        String company = clip(table.value(row, ImportField.COMPANY), 200);
        if (company == null) company = companyInName(row);
        String[] name = name(row, company);
        if (name == null) return null;
        return Client.builder()
                .firstName(clip(name[0], 255))
                .lastName(clip(name[1], 255))
                .companyName(company)
                .phone(phone(row, notice))
                .email(email(row, notice))
                .addressLine1(clip(join(table.values(row, ImportField.ADDRESS), " "), 255))
                .zipCode(zip(table.value(row, ImportField.ZIP)))
                .city(clip(table.value(row, ImportField.CITY), 255))
                .notes(clip(join(table.values(row, ImportField.NOTES), "\n"), 1000))
                .build();
    }

    /** Prénom et nom. Le prénom étant obligatoire, la civilité ou « M. ou Mme » en tient lieu à défaut. */
    private String[] name(Row row, String company) {
        String last = table.value(row, ImportField.LAST_NAME);
        String first = table.value(row, ImportField.FIRST_NAME);
        String full = table.value(row, ImportField.FULL_NAME);
        String civility = civility(table.value(row, ImportField.CIVILITY));

        if (last == null && full != null) {
            Matcher title = CIVILITY.matcher(full);
            if (title.find()) {
                if (civility == null) civility = civility(title.group(1));
                full = full.substring(title.end()).strip();
            }
            if (first == null && full.strip().equals(company)) {
                last = company;
            } else if (first == null) {
                String[] split = split(full);
                first = split[0];
                last = split[1];
            } else {
                last = full;
            }
        }
        if (last == null && first != null) {
            last = first;
            first = null;
        }
        if (first == null && last != null && last.equals(company)) {
            return new String[]{"Société", company};
        }
        if (last == null) {
            return company == null ? null : new String[]{"Société", company};
        }
        if (first == null) {
            first = civility != null ? civility : company != null ? "Société" : "M. ou Mme";
        }
        return new String[]{first, last};
    }

    /** « SARL Toits du Val » rangée dans la colonne du nom, faute de colonne société. */
    private String companyInName(Row row) {
        if (table.value(row, ImportField.FIRST_NAME) != null) return null;
        String last = table.value(row, ImportField.LAST_NAME);
        String name = last != null ? last : table.value(row, ImportField.FULL_NAME);
        return name != null && name.strip().contains(" ") && LEGAL_FORM.matcher(name).find() ? clip(name.strip(), 200) : null;
    }

    /** « DUPONT Jean » et « Jean DUPONT » : les capitales désignent le nom. Sinon, l'ordre annoncé par le titre. */
    private String[] split(String full) {
        String[] words = full.strip().split("\\s+");
        if (words.length < 2) return new String[]{null, full.strip()};
        List<String> upper = new ArrayList<>();
        List<String> others = new ArrayList<>();
        for (String word : words) {
            boolean capitals = word.length() > 1 && word.equals(word.toUpperCase(Locale.FRENCH))
                    && word.chars().anyMatch(Character::isLetter);
            (capitals ? upper : others).add(word);
        }
        if (!upper.isEmpty() && !others.isEmpty()) {
            return new String[]{String.join(" ", others), String.join(" ", upper)};
        }
        if (lastNameFirst) {
            String first = words[words.length - 1];
            return new String[]{first, full.strip().substring(0, full.strip().length() - first.length()).strip()};
        }
        return new String[]{words[0], full.strip().substring(words[0].length()).strip()};
    }

    private static String civility(String value) {
        return switch (ClientLookupService.fold(value)) {
            case "m", "mr", "monsieur" -> "M.";
            case "mme", "madame", "mlle", "mademoiselle" -> "Mme";
            case "m et mme", "mr et mme", "monsieur et madame" -> "M. et Mme";
            default -> null;
        };
    }

    /** Le portable d'abord : c'est lui qui reçoit les SMS. */
    private String phone(Row row, Consumer<String> notice) {
        List<String> values = table.values(row, ImportField.PHONE);
        List<String> phones = values.stream().flatMap(v -> java.util.Arrays.stream(v.split("[/;,]|\\s+ou\\s+")))
                .map(RowReader::formatPhone).filter(p -> p != null).toList();
        if (phones.isEmpty()) {
            if (!values.isEmpty()) notice.accept("Téléphone illisible, non repris : " + shorten(values.get(0)));
            return null;
        }
        return phones.stream().filter(p -> p.startsWith("06") || p.startsWith("07")).findFirst().orElse(phones.get(0));
    }

    /** Excel perd le zéro d'un numéro saisi comme un nombre : 612345678 redevient 06 12 34 56 78. */
    private static String formatPhone(String value) {
        String digits = ClientLookupService.normalizePhone(value.replace("(0)", ""));
        if (digits.length() == 9 && digits.charAt(0) != '0') digits = "0" + digits;
        if (digits.length() == 10 && digits.charAt(0) == '0') {
            return digits.replaceAll("(\\d{2})(?=\\d)", "$1 ");
        }
        return digits.length() >= 8 && digits.length() <= 15 ? value.strip() : null;
    }

    private String email(Row row, Consumer<String> notice) {
        String value = table.value(row, ImportField.EMAIL);
        if (value == null) return null;
        Matcher matcher = ImportTable.EMAIL.matcher(value);
        if (matcher.find() && matcher.group().length() <= 255) return matcher.group().toLowerCase(Locale.ROOT);
        notice.accept("Adresse e-mail illisible, non reprise : " + shorten(value));
        return null;
    }

    /** 1000 (Bourg-en-Bresse) a perdu son zéro dans Excel. */
    private static String zip(String value) {
        if (value == null) return null;
        String digits = value.replaceAll("\\s", "");
        return digits.matches("\\d{4}") ? "0" + digits : clip(digits.matches("\\d{5}") ? digits : value, 255);
    }

    /** Véhicule de la ligne, ou {@code null} s'il n'y en a pas ou s'il ne peut pas être reconnu ensuite. */
    Vehicle vehicle(Row row, Consumer<String> notice) {
        String brand = table.value(row, ImportField.BRAND);
        String model = table.value(row, ImportField.MODEL);
        String plate = table.value(row, ImportField.PLATE);
        String serial = clip(table.value(row, ImportField.SERIAL), 100);
        String label = table.value(row, ImportField.VEHICLE);

        if (label != null) {
            if (plate == null) {
                Matcher found = CURRENT_PLATE.matcher(label);
                if (found.find()) {
                    plate = found.group();
                    label = (label.substring(0, found.start()) + " " + label.substring(found.end())).strip();
                }
            }
            String[] words = java.util.Arrays.stream(label.split("[\\s,;]+"))
                    .filter(w -> w.chars().anyMatch(Character::isLetterOrDigit)).toArray(String[]::new);
            if (brand == null && words.length > 0) {
                int length = words.length > 1 && TWO_WORD_BRANDS.contains(
                        (words[0] + " " + words[1]).toLowerCase(Locale.ROOT)) ? 2 : 1;
                brand = join(List.of(words).subList(0, length), " ");
                if (model == null) model = join(List.of(words).subList(length, words.length), " ");
            } else if (model == null) {
                model = join(List.of(words), " ");
            }
        }
        if (brand == null && model == null && plate == null && serial == null) return null;

        boolean bike = garage.getGarageType() == GarageType.CYCLE
                || garage.getGarageType() == GarageType.MULTI && plate == null && serial != null;
        if (bike && brand == null && serial == null) {
            brand = model;
            model = null;
        }
        if (!bike) {
            String formatted = plate(plate);
            if (formatted == null) {
                notice.accept(plate == null ? "Véhicule sans immatriculation, non repris"
                        : "Immatriculation illisible, véhicule non repris : " + shorten(plate));
                return null;
            }
            plate = formatted;
        }
        String vin = table.value(row, ImportField.VIN);
        if (vin != null && (vin = vin.replaceAll("\\s", "").toUpperCase(Locale.ROOT)).length() > 17) {
            notice.accept("N° de châssis (VIN) trop long, non repris");
            vin = null;
        }
        return Vehicle.builder()
                .vehicleType(bike ? VehicleType.CYCLE : VehicleType.AUTO)
                .registrationNumber(bike ? null : plate)
                .serialNumber(serial)
                .brand(clip(brand, 255))
                .model(clip(model, 255))
                .vin(bike ? null : vin)
                .year(year(table.value(row, ImportField.YEAR)))
                .mileage(bike ? null : mileage(table.value(row, ImportField.MILEAGE)))
                .fuelType(bike ? null : fuel(table.value(row, ImportField.FUEL)))
                .nextMotDate(bike ? null : motDate(row, notice))
                .build();
    }

    private static String plate(String value) {
        if (value == null) return null;
        Matcher current = CURRENT_PLATE.matcher(value.strip());
        if (current.matches()) return (current.group(1) + "-" + current.group(2) + "-" + current.group(3)).toUpperCase(Locale.ROOT);
        Matcher old = OLD_PLATE.matcher(value.strip());
        if (old.matches()) return (old.group(1) + " " + old.group(2) + " " + old.group(3)).toUpperCase(Locale.ROOT);
        String other = value.strip().toUpperCase(Locale.ROOT);
        int length = ClientLookupService.alphanumeric(other).length();
        // Plaque étrangère ou provisoire : gardée telle quelle si elle en a la forme.
        return length >= 4 && other.length() <= 15 && other.chars().anyMatch(Character::isDigit) ? other : null;
    }

    private LocalDate motDate(Row row, Consumer<String> notice) {
        String value = table.value(row, ImportField.MOT_DATE);
        if (value == null) return null;
        LocalDate date = date(value);
        if (date == null) notice.accept("Date de contrôle technique illisible, non reprise : " + shorten(value));
        return date;
    }

    /** Date écrite (31/12/2026, 2026-12-31) ou nombre de jours d'une cellule Excel. */
    static LocalDate date(String value) {
        try {
            Matcher dayFirst = DAY_FIRST.matcher(value);
            if (dayFirst.matches()) {
                int year = Integer.parseInt(dayFirst.group(3));
                return LocalDate.of(year < 100 ? year + 2000 : year,
                        Integer.parseInt(dayFirst.group(2)), Integer.parseInt(dayFirst.group(1)));
            }
            Matcher yearFirst = YEAR_FIRST.matcher(value);
            if (yearFirst.matches()) {
                return LocalDate.of(Integer.parseInt(yearFirst.group(1)),
                        Integer.parseInt(yearFirst.group(2)), Integer.parseInt(yearFirst.group(3)));
            }
        } catch (DateTimeException e) {
            return null;
        }
        // 20 000 à 80 000 jours : de 1954 à 2119.
        return value.matches("[2-7]\\d{4}(\\.\\d+)?") ? SpreadsheetReader.excelDate(Double.parseDouble(value)) : null;
    }

    private static Integer year(String value) {
        if (value == null) return null;
        LocalDate date = date(value);
        if (date != null) {
            // « 12/05/98 » : l'an 2098 n'est pas encore sorti d'usine.
            return date.getYear() > LocalDate.now().getYear() + 1 ? date.getYear() - 100 : date.getYear();
        }
        Matcher year = YEAR.matcher(value);
        return year.find() ? Integer.valueOf(year.group()) : null;
    }

    private static Integer mileage(String value) {
        if (value == null) return null;
        String digits = value.replaceAll("[.,]\\d{1,2}$", "").replaceAll("\\D", "");
        if (digits.isEmpty() || digits.length() > 7) return null;
        return Integer.valueOf(digits);
    }

    /** Valeurs du formulaire véhicule. */
    private static String fuel(String value) {
        String folded = ClientLookupService.fold(value);
        if (folded.isEmpty()) return null;
        if (folded.contains("hybrid")) return "HYBRIDE";
        if (folded.contains("elec") || folded.equals("ev")) return "ELECTRIQUE";
        if (folded.contains("gpl")) return "GPL";
        if (folded.contains("diesel") || folded.contains("gazole") || folded.contains("gasoil") || folded.equals("go")) return "DIESEL";
        if (folded.contains("essence") || folded.startsWith("sp") || folded.equals("es") || folded.equals("e85")) return "ESSENCE";
        return "AUTRE";
    }

    private static String join(List<String> values, String separator) {
        String joined = values.stream().collect(Collectors.joining(separator)).strip();
        return joined.isEmpty() ? null : joined;
    }

    private static String clip(String value, int length) {
        return value == null || value.length() <= length ? value : value.substring(0, length).strip();
    }

    private static String shorten(String value) {
        return value.length() <= 40 ? value : value.substring(0, 40) + "…";
    }
}
