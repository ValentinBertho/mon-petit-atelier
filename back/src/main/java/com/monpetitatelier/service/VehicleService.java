package com.monpetitatelier.service;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.VehicleRepository;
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

    public record VehicleCreationResult(Vehicle vehicle, boolean wasExisting) {}

    @Transactional
    public VehicleCreationResult createVehicle(UUID garageId, Vehicle vehicle, UUID clientId) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", clientId));

        String reg = vehicle.getRegistrationNumber();
        if (reg != null && !reg.isBlank()) {
            java.util.Optional<Vehicle> existing = findByGarageAndPlate(garageId, reg);
            if (existing.isPresent()) {
                return new VehicleCreationResult(existing.get(), true);
            }
        }

        vehicle.setGarage(garage);
        vehicle.setClient(client);
        return new VehicleCreationResult(vehicleRepository.save(vehicle), false);
    }

    public Vehicle getVehicleById(UUID id, UUID garageId) {
        return vehicleRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", id));
    }

    public List<Vehicle> getVehiclesByClient(UUID clientId) {
        return vehicleRepository.findByClientId(clientId);
    }

    public List<Vehicle> getVehiclesByGarage(UUID garageId) {
        return vehicleRepository.findByGarageId(garageId);
    }

    @Transactional
    public Vehicle updateVehicle(UUID id, UUID garageId, Vehicle updates) {
        Vehicle vehicle = getVehicleById(id, garageId);

        if (updates.getRegistrationNumber() != null) {
            ensureUniqueRegistrationNumber(garageId, updates.getRegistrationNumber(), vehicle.getId());
            vehicle.setRegistrationNumber(updates.getRegistrationNumber());
        }
        if (updates.getVehicleType() != null) {
            vehicle.setVehicleType(updates.getVehicleType());
        }
        if (updates.getSerialNumber() != null) {
            vehicle.setSerialNumber(updates.getSerialNumber());
        }
        if (updates.getBrand() != null) {
            vehicle.setBrand(updates.getBrand());
        }
        if (updates.getModel() != null) {
            vehicle.setModel(updates.getModel());
        }
        if (updates.getYear() != null) {
            vehicle.setYear(updates.getYear());
        }
        if (updates.getVin() != null) {
            vehicle.setVin(updates.getVin());
        }
        if (updates.getFuelType() != null) {
            vehicle.setFuelType(updates.getFuelType());
        }
        if (updates.getMileage() != null) {
            vehicle.setMileage(updates.getMileage());
        }
        if (updates.getNextMotDate() != null) {
            vehicle.setNextMotDate(updates.getNextMotDate());
        }
        if (updates.getNextServiceDate() != null) {
            vehicle.setNextServiceDate(updates.getNextServiceDate());
        }
        if (updates.getNotes() != null) {
            vehicle.setNotes(updates.getNotes());
        }

        return vehicleRepository.save(vehicle);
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
        ensureUniqueRegistrationNumber(garageId, vehicle.getRegistrationNumber(), null);
        if (vehicle.getGarage() == null) {
            Garage garage = garageRepository.findById(garageId)
                    .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
            vehicle.setGarage(garage);
        }
        return vehicleRepository.save(vehicle);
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
        return vehicleRepository.save(vehicle);
    }

    @Transactional
    public Vehicle restoreVehicle(UUID id, UUID garageId) {
        Vehicle vehicle = vehicleRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", id));
        vehicle.setArchived(false);
        vehicle.setArchivedAt(null);
        return vehicleRepository.save(vehicle);
    }

    public List<Vehicle> getArchivedVehicles(UUID garageId) {
        return vehicleRepository.findArchivedByGarageId(garageId);
    }

    public List<Vehicle> searchByPlate(UUID garageId, String plate) {
        // registrationNumber is encrypted at rest — DB-level LIKE/REPLACE queries run on ciphertext.
        // Load all non-archived vehicles for the garage (JPA decrypts via EncryptedStringConverter)
        // then filter in Java on the plaintext value.
        String normalized = plate.toUpperCase().replaceAll("[^A-Z0-9]", "");
        if (normalized.isBlank()) return List.of();
        return vehicleRepository.findByGarageId(garageId).stream()
                .filter(v -> v.getRegistrationNumber() != null &&
                        v.getRegistrationNumber().toUpperCase().replaceAll("[^A-Z0-9]", "").contains(normalized))
                .collect(java.util.stream.Collectors.toList());
    }

    @Transactional
    public void hardDeleteVehicle(UUID id, UUID garageId) {
        Vehicle vehicle = vehicleRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", id));
        vehicleRepository.delete(vehicle);
    }
}
