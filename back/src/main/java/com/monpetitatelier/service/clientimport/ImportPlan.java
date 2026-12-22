package com.monpetitatelier.service.clientimport;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.service.ClientLookupService;
import com.monpetitatelier.util.SpreadsheetReader.Row;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Ce que l'import va faire, ligne par ligne, sans rien enregistrer. La relecture et l'import
 * passent par le même calcul : l'écran montre exactement ce qui sera créé.
 *
 * <p>Une fiche existante n'est jamais modifiée, un véhicule nouveau peut lui être ajouté. Deux
 * lignes désignent la même personne si le nom est le même et que rien ne le contredit. Un même
 * téléphone ou e-mail sous deux noms (un couple, une société) donne deux fiches et un avertissement :
 * mieux vaut une fiche de trop, visible, que deux clients mélangés.
 */
final class ImportPlan {

    /** Personne de l'atelier ou du fichier, avec les véhicules que l'import lui ajoute. */
    static final class Person {
        final Client client;
        final boolean known;
        final boolean archived;
        final List<Vehicle> ownVehicles = new ArrayList<>();
        final List<Vehicle> newVehicles = new ArrayList<>();

        Person(Client client, boolean known, boolean archived) {
            this.client = client;
            this.known = known;
            this.archived = archived;
        }

        String label() {
            return client.getFirstName() + " " + client.getLastName();
        }
    }

    /** @param skipped la ligne n'apporte rien à cause de ce point ; sinon simple avertissement */
    record Notice(int line, String name, String message, boolean skipped) {}

    final List<Person> newClients = new ArrayList<>();
    final List<Notice> notices = new ArrayList<>();
    /** Fiches déjà dans l'atelier retrouvées dans le fichier. */
    final Set<Person> recognised = new LinkedHashSet<>();
    int knownVehicles;

    private final Map<UUID, Person> byId = new HashMap<>();
    private final Map<String, List<Person>> byName = new HashMap<>();
    private final Map<String, Person> byPhone = new HashMap<>();
    private final Map<String, Person> byEmail = new HashMap<>();
    /** Plaque ou n° de série, préfixé par le type : « A:AB123CD ». */
    private final Map<String, Person> byVehicle = new HashMap<>();

    static ImportPlan of(ImportTable table, Garage garage, List<Client> clients, List<Client> archivedClients,
                         List<Vehicle> vehicles) {
        ImportPlan plan = new ImportPlan();
        clients.forEach(c -> plan.addKnown(c, false));
        archivedClients.forEach(c -> plan.addKnown(c, true));
        for (Vehicle vehicle : vehicles) {
            Person owner = plan.byId.computeIfAbsent(vehicle.getClient().getId(),
                    id -> new Person(vehicle.getClient(), true, false));
            owner.ownVehicles.add(vehicle);
            String code = vehicleCode(vehicle);
            if (code != null) plan.byVehicle.put(code, owner);
        }
        RowReader reader = new RowReader(table, garage);
        table.rows().forEach(row -> plan.addRow(reader, row));
        return plan;
    }

    int newVehicleCount() {
        return newClients.stream().mapToInt(p -> p.newVehicles.size()).sum()
                + recognised.stream().mapToInt(p -> p.newVehicles.size()).sum();
    }

    private void addKnown(Client client, boolean archived) {
        Person person = new Person(client, true, archived);
        byId.put(client.getId(), person);
        index(person);
    }

    private void index(Person person) {
        byName.computeIfAbsent(nameKey(person.client), k -> new ArrayList<>()).add(person);
        String phone = ClientLookupService.normalizePhone(person.client.getPhone());
        if (phone.length() >= 9) byPhone.putIfAbsent(phone, person);
        if (!isBlank(person.client.getEmail())) byEmail.putIfAbsent(person.client.getEmail().strip().toLowerCase(java.util.Locale.ROOT), person);
    }

    private void addRow(RowReader reader, Row row) {
        List<String> remarks = new ArrayList<>();
        Client client = reader.client(row, remarks::add);
        if (client == null) {
            notices.add(new Notice(row.number(), null, "Nom du client manquant, ligne non reprise", true));
            return;
        }
        String name = client.getFirstName() + " " + client.getLastName();
        Vehicle vehicle = reader.vehicle(row, remarks::add);
        Person vehicleOwner = vehicle == null || vehicleCode(vehicle) == null ? null : byVehicle.get(vehicleCode(vehicle));

        Person person = findSame(client, vehicleOwner);
        if (person == null) {
            person = addNew(client, remarks);
        } else {
            if (person.known) recognised.add(person);
            else complete(person, client);
        }
        if (person.archived) {
            notices.add(new Notice(row.number(), name, "Déjà dans vos clients archivés, ligne non reprise", true));
            return;
        }
        if (vehicle != null) addVehicle(person, vehicle, vehicleOwner, remarks);
        remarks.forEach(r -> notices.add(new Notice(row.number(), name, r, false)));
    }

    private Person findSame(Client client, Person vehicleOwner) {
        List<Person> sameName = byName.getOrDefault(nameKey(client), List.of());
        if (vehicleOwner != null && nameKey(vehicleOwner.client).equals(nameKey(client))) return vehicleOwner;
        return sameName.stream().filter(p -> sharesContact(p.client, client)).findFirst()
                .orElseGet(() -> sameName.stream().filter(p -> !contradicts(p.client, client)).findFirst().orElse(null));
    }

    private static boolean sharesContact(Client a, Client b) {
        String phone = ClientLookupService.normalizePhone(a.getPhone());
        return phone.length() >= 9 && phone.equals(ClientLookupService.normalizePhone(b.getPhone()))
                || !isBlank(a.getEmail()) && a.getEmail().strip().equalsIgnoreCase(b.getEmail());
    }

    /** Même nom mais téléphone, e-mail ou code postal différents : peut-être un homonyme. */
    private static boolean contradicts(Client a, Client b) {
        return differ(ClientLookupService.normalizePhone(a.getPhone()), ClientLookupService.normalizePhone(b.getPhone()))
                || differ(a.getEmail(), b.getEmail())
                || differ(a.getZipCode(), b.getZipCode());
    }

    private static boolean differ(String a, String b) {
        return !isBlank(a) && !isBlank(b) && !a.strip().equalsIgnoreCase(b.strip());
    }

    private Person addNew(Client client, List<String> remarks) {
        if (byName.containsKey(nameKey(client))) {
            remarks.add("Même nom qu'une autre fiche, coordonnées différentes : fiche à part");
        }
        String phone = ClientLookupService.normalizePhone(client.getPhone());
        Person samePhone = phone.length() >= 9 ? byPhone.get(phone) : null;
        if (samePhone != null && !nameKey(samePhone.client).equals(nameKey(client))) {
            remarks.add("Même téléphone que " + samePhone.label() + " : fiche à part");
        }
        // Un e-mail ne sert qu'à une fiche par atelier : il ouvre l'espace client.
        Person sameEmail = isBlank(client.getEmail()) ? null : byEmail.get(client.getEmail());
        if (sameEmail != null) {
            remarks.add("E-mail déjà utilisé par " + sameEmail.label() + ", non repris ici");
            client.setEmail(null);
        }
        Person person = new Person(client, false, false);
        newClients.add(person);
        index(person);
        return person;
    }

    /** Un client sur plusieurs lignes : une ligne peut donner le téléphone et une autre l'e-mail. */
    private void complete(Person person, Client more) {
        Client client = person.client;
        if (isBlank(client.getPhone())) client.setPhone(more.getPhone());
        if (isBlank(client.getEmail()) && !isBlank(more.getEmail()) && !byEmail.containsKey(more.getEmail())) {
            client.setEmail(more.getEmail());
        }
        if (isBlank(client.getAddressLine1())) client.setAddressLine1(more.getAddressLine1());
        if (isBlank(client.getZipCode())) client.setZipCode(more.getZipCode());
        if (isBlank(client.getCity())) client.setCity(more.getCity());
        if (isBlank(client.getCompanyName())) client.setCompanyName(more.getCompanyName());
        if (isBlank(client.getNotes())) client.setNotes(more.getNotes());
        String phone = ClientLookupService.normalizePhone(client.getPhone());
        if (phone.length() >= 9) byPhone.putIfAbsent(phone, person);
        if (!isBlank(client.getEmail())) byEmail.putIfAbsent(client.getEmail(), person);
    }

    private void addVehicle(Person person, Vehicle vehicle, Person owner, List<String> remarks) {
        if (owner != null) {
            knownVehicles++;
            if (owner != person) {
                remarks.add(vehicle.getDisplayLabel() + " est déjà dans la fiche de " + owner.label() + ", véhicule non repris");
            }
            return;
        }
        // Un vélo sans numéro de série se reconnaît à sa marque et son modèle, chez le même client.
        if (vehicleCode(vehicle) == null && person.ownVehicles.stream().anyMatch(v -> v.isCycle() && sameModel(v, vehicle))) {
            knownVehicles++;
            return;
        }
        person.newVehicles.add(vehicle);
        person.ownVehicles.add(vehicle);
        if (vehicleCode(vehicle) != null) byVehicle.put(vehicleCode(vehicle), person);
    }

    private static boolean sameModel(Vehicle a, Vehicle b) {
        return ClientLookupService.fold(Objects.toString(a.getBrand(), "") + " " + Objects.toString(a.getModel(), ""))
                .equals(ClientLookupService.fold(Objects.toString(b.getBrand(), "") + " " + Objects.toString(b.getModel(), "")));
    }

    private static String vehicleCode(Vehicle vehicle) {
        String code = ClientLookupService.alphanumeric(vehicle.getIdentifier());
        return code.isEmpty() ? null : (vehicle.isCycle() ? "V:" : "A:") + code;
    }

    private static String nameKey(Client client) {
        return ClientLookupService.sortedWords(client.getFirstName() + " " + client.getLastName());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
