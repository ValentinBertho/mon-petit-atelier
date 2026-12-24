package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.ClientMatchResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.VehicleRepository;
import com.monpetitatelier.util.WorkshopClock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Reconnaît un client déjà connu de l'atelier, pour ne pas créer deux fiches pour la même personne.
 *
 * <p>Le tri se fait en Java : plaques et VIN sont chiffrés au repos, et les téléphones sont saisis
 * dans tous les formats.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClientLookupService {

    private static final int MAX_RESULTS = 6;
    private static final List<AppointmentStatus> OPEN_APPOINTMENTS =
            List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.IN_PROGRESS);

    private final ClientRepository clientRepository;
    private final VehicleRepository vehicleRepository;
    private final AppointmentRepository appointmentRepository;

    /** Recherche en cours de frappe : nom, téléphone, plaque, n° de série, marque ou modèle. */
    public List<ClientMatchResponse> lookup(UUID garageId, String query) {
        String folded = fold(query);
        if (folded.length() < 2) return List.of();
        String[] words = folded.split(" ");
        String digits = normalizePhone(query);
        boolean looksLikePhone = digits.length() >= 4 && query.chars().noneMatch(Character::isLetter);
        String code = alphanumeric(query);

        List<Appointment> appointments = todayAppointments(garageId);
        Map<UUID, List<Vehicle>> vehiclesByClient = vehiclesByClient(garageId);
        // Réservé en ligne avec la voiture d'une autre fiche : qui arrive aujourd'hui avec elle se retrouve par sa plaque.
        for (Appointment appointment : appointments) {
            Vehicle vehicle = appointment.getVehicle();
            if (vehicle != null && !vehicle.getClient().getId().equals(appointment.getClient().getId())) {
                vehiclesByClient.computeIfAbsent(appointment.getClient().getId(), id -> new ArrayList<>()).add(vehicle);
            }
        }
        List<Found> found = new ArrayList<>();
        for (Client client : clientRepository.findByGarageId(garageId)) {
            List<Vehicle> vehicles = vehiclesByClient.getOrDefault(client.getId(), List.of());
            Vehicle byCode = code.length() < 3 ? null : vehicles.stream()
                    .filter(v -> VehicleService.matchesPlateOrSerial(v, code)).findFirst().orElse(null);
            String name = fold(client.getFirstName() + " " + client.getLastName() + " "
                    + Objects.toString(client.getCompanyName(), ""));

            if (byCode != null) {
                found.add(new Found(client, vehicles, byCode, 0));
            } else if (looksLikePhone && normalizePhone(client.getPhone()).contains(digits)) {
                found.add(new Found(client, vehicles, null, 0));
            } else if (containsAll(name, words)) {
                found.add(new Found(client, vehicles, null, 1));
            } else {
                vehicles.stream()
                        .filter(v -> containsAll(name + " " + fold(Objects.toString(v.getBrand(), "") + " "
                                + Objects.toString(v.getModel(), "")), words))
                        .findFirst()
                        .ifPresent(v -> found.add(new Found(client, vehicles, v, 2)));
            }
        }
        found.sort(Comparator.comparingInt(Found::rank)
                .thenComparing(f -> fold(f.client().getLastName() + " " + f.client().getFirstName())));
        return toResponses(appointments, found.stream().limit(MAX_RESULTS).toList(), null);
    }

    /**
     * Fiches qui désignent la même personne, de la correspondance la plus sûre à la moins sûre :
     * même plaque, même téléphone, même nom. Une seule catégorie est renvoyée.
     */
    public List<ClientMatchResponse> findKnown(UUID garageId, String name, String phone, String plate) {
        Map<UUID, List<Vehicle>> vehiclesByClient = vehiclesByClient(garageId);
        List<Client> clients = clientRepository.findByGarageId(garageId);

        String code = alphanumeric(plate);
        if (!code.isEmpty()) {
            List<Found> byPlate = new ArrayList<>();
            vehiclesByClient.values().stream().flatMap(List::stream)
                    .filter(v -> !v.isCycle() && alphanumeric(v.getRegistrationNumber()).equals(code))
                    .forEach(v -> byPlate.add(new Found(v.getClient(),
                            vehiclesByClient.get(v.getClient().getId()), v, 0)));
            if (!byPlate.isEmpty()) return toResponses(todayAppointments(garageId), byPlate, "PLATE");
        }

        String number = normalizePhone(phone);
        if (number.length() >= 9) {
            List<Found> byPhone = clients.stream()
                    .filter(c -> normalizePhone(c.getPhone()).equals(number))
                    .map(c -> new Found(c, vehiclesByClient.getOrDefault(c.getId(), List.of()), null, 0))
                    .limit(MAX_RESULTS).toList();
            if (!byPhone.isEmpty()) return toResponses(todayAppointments(garageId), byPhone, "PHONE");
        }

        String wanted = sortedWords(name);
        if (wanted.isEmpty()) return List.of();
        List<Found> byName = clients.stream()
                .filter(c -> sortedWords(c.getFirstName() + " " + c.getLastName()).equals(wanted))
                .map(c -> new Found(c, vehiclesByClient.getOrDefault(c.getId(), List.of()), null, 0))
                .limit(MAX_RESULTS).toList();
        return toResponses(todayAppointments(garageId), byName, "NAME");
    }

    private record Found(Client client, List<Vehicle> vehicles, Vehicle matched, int rank) {}

    private Map<UUID, List<Vehicle>> vehiclesByClient(UUID garageId) {
        return vehicleRepository.findByGarageId(garageId).stream()
                .collect(Collectors.groupingBy(v -> v.getClient().getId()));
    }

    private List<Appointment> todayAppointments(UUID garageId) {
        LocalDate today = WorkshopClock.now().toLocalDate();
        return appointmentRepository.findByGarageIdAndStatusInAndStartTimeBetween(
                garageId, OPEN_APPOINTMENTS, today.atStartOfDay(), today.plusDays(1).atStartOfDay().minusNanos(1));
    }

    private List<ClientMatchResponse> toResponses(List<Appointment> appointments, List<Found> found, String reason) {
        return found.stream().map(f -> ClientMatchResponse.builder()
                .clientId(f.client().getId())
                .firstName(f.client().getFirstName())
                .lastName(f.client().getLastName())
                .phone(f.client().getPhone())
                .vehicles(f.vehicles().stream()
                        .map(v -> new ClientMatchResponse.VehicleChoice(v.getId(), v.getDisplayLabel(), v.isCycle()))
                        .toList())
                .matchedVehicleId(f.matched() != null ? f.matched().getId() : null)
                .appointment(todayAppointment(appointments, f.client()))
                .reason(reason)
                .build()).toList();
    }

    private ClientMatchResponse.TodayAppointment todayAppointment(List<Appointment> appointments, Client client) {
        return appointments.stream()
                .filter(a -> a.getClient() != null && a.getClient().getId().equals(client.getId()))
                .min(Comparator.comparing(Appointment::getStartTime))
                .map(a -> new ClientMatchResponse.TodayAppointment(a.getId(), a.getStartTime(),
                        a.getService() != null ? a.getService().getName() : null,
                        a.getVehicle() != null ? a.getVehicle().getId() : null))
                .orElse(null);
    }

    private static boolean containsAll(String text, String[] words) {
        return Arrays.stream(words).allMatch(text::contains);
    }

    /** Minuscules, sans accents, mots séparés par une espace. */
    public static String fold(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** « Robin Julie » et « Julie Robin » désignent la même personne. */
    public static String sortedWords(String value) {
        return Arrays.stream(fold(value).split(" ")).filter(w -> !w.isEmpty()).sorted()
                .collect(Collectors.joining(" "));
    }

    public static String alphanumeric(String value) {
        return value == null ? "" : value.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    /** 06 12 34 56 78, 06.12.34.56.78 et +33 6 12 34 56 78 sont le même numéro. */
    public static String normalizePhone(String phone) {
        if (phone == null) return "";
        String digits = phone.replaceAll("\\D", "");
        if (digits.startsWith("0033")) digits = digits.substring(2);
        return digits.startsWith("33") && digits.length() >= 11 ? "0" + digits.substring(digits.length() - 9) : digits;
    }
}
