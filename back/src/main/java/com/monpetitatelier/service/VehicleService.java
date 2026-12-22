package com.monpetitatelier.service;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.VehicleType;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.VehicleRepository;
import com.monpetitatelier.util.AuditAction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final ClientRepository clientRepository;
    private final GarageRepository garageRepository;
    private final AuditLogService auditLogService;

    public record VehicleCreationResult(Vehicle vehicle, boolean wasExisting) {}

    @Transactional
    public VehicleCreationResult createVehicle(UUID garageId, Vehicle vehicle, UUID clientId) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        Client client = clientRepository.findByIdAndGarageId(clientId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", clientId));

        java.util.Optional<Vehicle> existing = findExisting(garageId, vehicle);
        if (existing.isPresent()) {
            return new VehicleCreationResult(existing.get(), true);
        }

        vehicle.setGarage(garage);
        vehicle.setClient(client);
        Vehicle saved = vehicleRepository.save(vehicle);
        auditVehicle(AuditAction.VEHICLE_CREATED, saved, garageId, "Véhicule ajouté au parc");
        return new VehicleCreationResult(saved, false);
    }

    public Vehicle getVehicleById(UUID id, UUID garageId) {
        return vehicleRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", id));
    }

    public List<Vehicle> getVehiclesByClient(UUID clientId, UUID garageId) {
        return vehicleRepository.findByClientId(clientId).stream()
                .filter(v -> v.getGarage().getId().equals(garageId))
                .collect(java.util.stream.Collectors.toList());
    }

    public List<Vehicle> getVehiclesByGarage(UUID garageId) {
        return vehicleRepository.findByGarageId(garageId);
    }

    public org.springframework.data.domain.Page<Vehicle> getVehiclesByGarage(
            UUID garageId, org.springframework.data.domain.Pageable pageable) {
        return vehicleRepository.findByGarageId(garageId, pageable);
    }

    @Transactional
    public Vehicle updateVehicle(UUID id, UUID garageId, Vehicle updates) {
        Vehicle vehicle = getVehicleById(id, garageId);
        // Comme pour le client : on note les champs touchés, pas leur valeur. Immatriculation et
        // VIN sont chiffrés au repos, les recopier dans audit_logs les remettrait en clair.
        List<String> changed = new java.util.ArrayList<>();

        if (updates.getRegistrationNumber() != null) {
            ensureUniqueRegistrationNumber(garageId, updates.getRegistrationNumber(), vehicle.getId());
            track(changed, "immatriculation", vehicle.getRegistrationNumber(), updates.getRegistrationNumber());
            vehicle.setRegistrationNumber(updates.getRegistrationNumber());
        }
        if (updates.getVehicleType() != null) {
            track(changed, "type", vehicle.getVehicleType(), updates.getVehicleType());
            vehicle.setVehicleType(updates.getVehicleType());
        }
        if (updates.getBikeType() != null) {
            track(changed, "type de vélo", vehicle.getBikeType(), updates.getBikeType());
            vehicle.setBikeType(updates.getBikeType());
        }
        if (!vehicle.isCycle()) {
            vehicle.setBikeType(null);
        }
        if (updates.getSerialNumber() != null) {
            if (vehicle.isCycle()) {
                ensureUniqueSerialNumber(garageId, updates.getSerialNumber(), vehicle.getId());
            }
            track(changed, "n° de série", vehicle.getSerialNumber(), updates.getSerialNumber());
            vehicle.setSerialNumber(updates.getSerialNumber());
        }
        if (updates.getBrand() != null) {
            track(changed, "marque", vehicle.getBrand(), updates.getBrand());
            vehicle.setBrand(updates.getBrand());
        }
        if (updates.getModel() != null) {
            track(changed, "modèle", vehicle.getModel(), updates.getModel());
            vehicle.setModel(updates.getModel());
        }
        if (updates.getYear() != null) {
            track(changed, "année", vehicle.getYear(), updates.getYear());
            vehicle.setYear(updates.getYear());
        }
        if (updates.getVin() != null) {
            track(changed, "VIN", vehicle.getVin(), updates.getVin());
            vehicle.setVin(updates.getVin());
        }
        if (updates.getFuelType() != null) {
            track(changed, "carburant", vehicle.getFuelType(), updates.getFuelType());
            vehicle.setFuelType(updates.getFuelType());
        }
        if (updates.getMileage() != null) {
            track(changed, "kilométrage", vehicle.getMileage(), updates.getMileage());
            vehicle.setMileage(updates.getMileage());
        }
        if (updates.getNextMotDate() != null) {
            track(changed, "date de CT", vehicle.getNextMotDate(), updates.getNextMotDate());
            vehicle.setNextMotDate(updates.getNextMotDate());
        }
        if (updates.getNextServiceDate() != null) {
            track(changed, "date de révision", vehicle.getNextServiceDate(), updates.getNextServiceDate());
            vehicle.setNextServiceDate(updates.getNextServiceDate());
        }
        if (updates.getNotes() != null) {
            track(changed, "notes", vehicle.getNotes(), updates.getNotes());
            vehicle.setNotes(updates.getNotes());
        }

        Vehicle saved = vehicleRepository.save(vehicle);
        if (!changed.isEmpty()) {
            auditVehicle(AuditAction.VEHICLE_UPDATED, saved, garageId,
                    "Fiche véhicule modifiée (" + String.join(", ", changed) + ")");
        }
        return saved;
    }

    /** Note le nom du champ si la valeur change réellement. */
    private static void track(List<String> changed, String field, Object before, Object after) {
        if (!java.util.Objects.equals(before, after)) {
            changed.add(field);
        }
    }

    /**
     * Entrée d'audit d'un véhicule : marque et modèle suffisent à l'identifier dans le journal,
     * la plaque et le VIN restent hors de {@code audit_logs}.
     */
    private void auditVehicle(String action, Vehicle vehicle, UUID garageId, String summary) {
        auditLogService.logCurrentUser(garageId, action, AuditAction.ENTITY_VEHICLE, vehicle.getId().toString(),
                String.format("%s — %s %s — garage=%s", summary,
                        vehicle.getBrand() != null ? vehicle.getBrand() : "?",
                        vehicle.getModel() != null ? vehicle.getModel() : "?", garageId));
    }

    /**
     * Type de véhicule imposé par l'atelier : vélo pour un atelier vélo, auto pour un atelier
     * auto ou moto, au choix pour un atelier multi-activité (auto si rien n'est précisé).
     */
    public static VehicleType resolveVehicleType(Garage garage, VehicleType requested) {
        if (garage == null || garage.getGarageType() == null) {
            return requested != null ? requested : VehicleType.AUTO;
        }
        return switch (garage.getGarageType()) {
            case CYCLE -> VehicleType.CYCLE;
            case MULTI -> requested != null ? requested : VehicleType.AUTO;
            default -> VehicleType.AUTO;
        };
    }

    /**
     * Un véhicule doit pouvoir être reconnu : une auto par sa plaque, un vélo par sa marque ou
     * son numéro de série (beaucoup de vélos n'en ont pas de lisible).
     */
    public static void validateIdentification(Vehicle vehicle) {
        if (vehicle.isCycle()) {
            if (isBlank(vehicle.getBrand()) && isBlank(vehicle.getSerialNumber())) {
                throw new BadRequestException("Indiquez au moins la marque ou le numéro de série du vélo.");
            }
            return;
        }
        if (isBlank(vehicle.getRegistrationNumber())) {
            throw new BadRequestException("L'immatriculation est obligatoire.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * Véhicule déjà connu de l'atelier : par la plaque pour une auto, par le numéro de série pour
     * un vélo. Un vélo sans numéro de série n'est jamais rapproché (deux vélos de la même marque
     * peuvent appartenir au même client).
     */
    public java.util.Optional<Vehicle> findExisting(UUID garageId, Vehicle candidate) {
        if (candidate.isCycle()) {
            return findByGarageAndSerial(garageId, candidate.getSerialNumber());
        }
        return findByGarageAndPlate(garageId, candidate.getRegistrationNumber());
    }

    /** Normalize a serial number for comparison: uppercase, alphanumeric only. */
    private static String normalizeSerial(String serial) {
        return serial == null ? "" : serial.toUpperCase().replaceAll("[^A-Z0-9]", "");
    }

    /** Vélo non archivé de l'atelier portant ce numéro de série (casse, espaces et tirets ignorés). */
    public java.util.Optional<Vehicle> findByGarageAndSerial(UUID garageId, String serialNumber) {
        String normalized = normalizeSerial(serialNumber);
        if (normalized.isBlank()) {
            return java.util.Optional.empty();
        }
        return vehicleRepository.findByGarageId(garageId).stream()
                .filter(Vehicle::isCycle)
                .filter(v -> normalizeSerial(v.getSerialNumber()).equals(normalized))
                .findFirst();
    }

    private void ensureUniqueSerialNumber(UUID garageId, String serialNumber, UUID currentVehicleId) {
        findByGarageAndSerial(garageId, serialNumber)
                .filter(existing -> currentVehicleId == null || !existing.getId().equals(currentVehicleId))
                .ifPresent(existing -> {
                    throw new ConflictException("Un vélo avec ce numéro de série existe déjà dans cet atelier.");
                });
    }

    /** Normalize a plate for comparison: uppercase, alphanumeric only. */
    private static String normalizePlate(String plate) {
        return plate == null ? "" : plate.toUpperCase().replaceAll("[^A-Z0-9]", "");
    }

    /**
     * Find a non-archived vehicle by plate within a garage.
     * registrationNumber is encrypted at rest, so DB-level comparison runs on ciphertext and never
     * matches — we load the garage's vehicles (JPA decrypts) and compare the normalized plaintext.
     */
    public java.util.Optional<Vehicle> findByGarageAndPlate(UUID garageId, String registrationNumber) {
        String normalized = normalizePlate(registrationNumber);
        if (normalized.isBlank()) {
            return java.util.Optional.empty();
        }
        return vehicleRepository.findByGarageId(garageId).stream()
                .filter(v -> normalizePlate(v.getRegistrationNumber()).equals(normalized))
                .findFirst();
    }

    @Transactional
    public Vehicle createVehicle(UUID garageId, Vehicle vehicle) {
        if (vehicle.isCycle()) {
            ensureUniqueSerialNumber(garageId, vehicle.getSerialNumber(), null);
        } else {
            ensureUniqueRegistrationNumber(garageId, vehicle.getRegistrationNumber(), null);
        }
        if (vehicle.getGarage() == null) {
            Garage garage = garageRepository.findById(garageId)
                    .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
            vehicle.setGarage(garage);
        }
        Vehicle saved = vehicleRepository.save(vehicle);
        auditVehicle(AuditAction.VEHICLE_CREATED, saved, garageId, "Véhicule ajouté au parc");
        return saved;
    }

    private void ensureUniqueRegistrationNumber(UUID garageId, String registrationNumber, UUID currentVehicleId) {
        if (registrationNumber == null || registrationNumber.isBlank()) {
            return;
        }

        findByGarageAndPlate(garageId, registrationNumber)
                .filter(existing -> currentVehicleId == null || !existing.getId().equals(currentVehicleId))
                .ifPresent(existing -> {
                    throw new ConflictException("Un véhicule avec cette plaque existe déjà dans ce garage.");
                });
    }

    @Transactional
    public Vehicle archiveVehicle(UUID id, UUID garageId) {
        Vehicle vehicle = getVehicleById(id, garageId);
        vehicle.setArchived(true);
        vehicle.setArchivedAt(java.time.LocalDateTime.now());
        Vehicle saved = vehicleRepository.save(vehicle);
        auditVehicle(AuditAction.VEHICLE_ARCHIVED, saved, garageId, "Véhicule archivé");
        return saved;
    }

    @Transactional
    public Vehicle restoreVehicle(UUID id, UUID garageId) {
        Vehicle vehicle = vehicleRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", id));
        vehicle.setArchived(false);
        vehicle.setArchivedAt(null);
        Vehicle saved = vehicleRepository.save(vehicle);
        auditVehicle(AuditAction.VEHICLE_RESTORED, saved, garageId, "Véhicule désarchivé");
        return saved;
    }

    public List<Vehicle> getArchivedVehicles(UUID garageId) {
        return vehicleRepository.findArchivedByGarageId(garageId);
    }

    /**
     * Recherche libre dans le parc : immatriculation, VIN, marque, modèle, nom du client.
     *
     * <p>Comme {@link #searchByPlate}, le filtrage se fait en Java : immatriculation et VIN sont
     * chiffrés au repos, un LIKE en base tournerait sur le chiffré. La liste elle-même est
     * paginée ; cette recherche reste un balayage, mais elle n'est déclenchée que par une saisie
     * explicite de l'utilisateur.
     */
    public List<Vehicle> search(UUID garageId, String query) {
        String needle = query == null ? "" : query.trim().toLowerCase();
        if (needle.isBlank()) return List.of();
        String plateNeedle = needle.toUpperCase().replaceAll("[^A-Z0-9]", "");

        return vehicleRepository.findByGarageId(garageId).stream()
                .filter(v -> matches(v, needle, plateNeedle))
                .collect(java.util.stream.Collectors.toList());
    }

    private boolean matches(Vehicle vehicle, String needle, String plateNeedle) {
        if (matchesPlateOrSerial(vehicle, plateNeedle)) {
            return true;
        }
        if (contains(vehicle.getVin(), needle)
                || contains(vehicle.getBrand(), needle)
                || contains(vehicle.getModel(), needle)) {
            return true;
        }
        Client owner = vehicle.getClient();
        return owner != null
                && contains(owner.getFirstName() + " " + owner.getLastName(), needle);
    }

    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }

    public List<Vehicle> searchByPlate(UUID garageId, String plate) {
        // registrationNumber is encrypted at rest — DB-level LIKE/REPLACE queries run on ciphertext.
        // Load all non-archived vehicles for the garage (JPA decrypts via EncryptedStringConverter)
        // then filter in Java on the plaintext value.
        String normalized = plate.toUpperCase().replaceAll("[^A-Z0-9]", "");
        if (normalized.isBlank()) return List.of();
        return vehicleRepository.findByGarageId(garageId).stream()
                .filter(v -> matchesPlateOrSerial(v, normalized))
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * La plaque d'une auto ou le numéro de série d'un vélo contient {@code normalized}
     * (majuscules, lettres et chiffres seulement). Sert aux recherches « par plaque ».
     */
    public static boolean matchesPlateOrSerial(Vehicle vehicle, String normalized) {
        if (normalized == null || normalized.isBlank()) return false;
        if (vehicle.isCycle() && normalizeSerial(vehicle.getSerialNumber()).contains(normalized)) {
            return true;
        }
        return normalizePlate(vehicle.getRegistrationNumber()).contains(normalized);
    }

    @Transactional
    public void hardDeleteVehicle(UUID id, UUID garageId) {
        Vehicle vehicle = vehicleRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", id));
        auditVehicle(AuditAction.VEHICLE_DELETED, vehicle, garageId, "Véhicule supprimé définitivement");
        vehicleRepository.delete(vehicle);
    }
}
