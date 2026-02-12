package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.PublicAppointmentRequest;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.entity.enums.VehicleType;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.exception.SlotNotAvailableException;
import com.monpetitatelier.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PublicAppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final ClientRepository clientRepository;
    private final UserRepository userRepository;
    private final VehicleRepository vehicleRepository;
    private final GarageRepository garageRepository;
    private final GarageServiceRepository garageServiceRepository;
    private final PasswordEncoder passwordEncoder;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%";

    @Transactional
    public Appointment createPublicAppointment(UUID garageId, PublicAppointmentRequest request) {
        // 1. Validate garage exists
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        // 2. Validate service exists
        GarageService service = garageServiceRepository.findById(request.getServiceId())
                .orElseThrow(() -> new ResourceNotFoundException("GarageService", "id", request.getServiceId()));

        // 3. Validate slot is available
        LocalDateTime endTime = request.getStartTime().plusMinutes(service.getDurationMinutes());
        List<Appointment> overlapping = appointmentRepository.findOverlapping(
                garageId, request.getStartTime(), endTime
        );
        if (!overlapping.isEmpty()) {
            throw new SlotNotAvailableException("The selected time slot is not available");
        }

        // 4. Validate appointment is not in the past
        if (request.getStartTime().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Cannot create appointment in the past");
        }

        // 5. Find or create client and user
        Client client = findOrCreateClient(garage, request);

        // 6. Find or create vehicle
        Vehicle vehicle = findOrCreateVehicle(garage, client, request);

        // 7. Create appointment
        Appointment appointment = Appointment.builder()
                .garage(garage)
                .client(client)
                .vehicle(vehicle)
                .service(service)
                .startTime(request.getStartTime())
                .endTime(endTime)
                .status(AppointmentStatus.PENDING)
                .clientNotes(request.getClientNotes())
                .build();

        return appointmentRepository.save(appointment);
    }

    private Client findOrCreateClient(Garage garage, PublicAppointmentRequest request) {
        // Try to find existing client by email
        Optional<Client> existingByEmail = clientRepository.findAll().stream()
                .filter(c -> c.getEmail() != null && c.getEmail().equalsIgnoreCase(request.getEmail()))
                .filter(c -> c.getGarages().contains(garage))
                .findFirst();

        if (existingByEmail.isPresent()) {
            Client client = existingByEmail.get();
            // Update consent if changed
            if (request.getConsentGiven() != null && request.getConsentGiven() != client.isConsentGiven()) {
                client.setConsentGiven(request.getConsentGiven());
                clientRepository.save(client);
            }
            return client;
        }

        // Check if user account exists with this email
        Optional<User> existingUser = userRepository.findByEmail(request.getEmail());

        User user;
        if (existingUser.isEmpty()) {
            // Create new user account with random password
            String temporaryPassword = generateTemporaryPassword();
            user = User.builder()
                    .email(request.getEmail())
                    .password(passwordEncoder.encode(temporaryPassword))
                    .firstName(request.getFirstName())
                    .lastName(request.getLastName())
                    .phone(request.getPhone())
                    .role(UserRole.CLIENT)
                    .enabled(true)
                    .build();
            user = userRepository.save(user);

            log.info("Created new user account for client: {} - Temporary password: {}",
                     request.getEmail(), temporaryPassword);
            // TODO: Send welcome email with temporary password
        } else {
            user = existingUser.get();
        }

        // Create client profile
        Client client = Client.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .phone(request.getPhone())
                .addressLine1(request.getAddressLine1())
                .zipCode(request.getZipCode())
                .city(request.getCity())
                .consentGiven(request.getConsentGiven() != null ? request.getConsentGiven() : false)
                .user(user)
                .build();

        client.getGarages().add(garage);
        return clientRepository.save(client);
    }

    private Vehicle findOrCreateVehicle(Garage garage, Client client, PublicAppointmentRequest request) {
        // Try to find existing vehicle by registration number
        Optional<Vehicle> existing = vehicleRepository
                .findByRegistrationNumberAndGarageId(request.getRegistrationNumber(), garage.getId());

        if (existing.isPresent()) {
            return existing.get();
        }

        // Create new vehicle
        Vehicle vehicle = Vehicle.builder()
                .registrationNumber(request.getRegistrationNumber())
                .brand(request.getBrand())
                .model(request.getModel())
                .year(request.getYear())
                .fuelType(request.getFuelType())
                .vehicleType(VehicleType.AUTO)
                .garage(garage)
                .client(client)
                .build();

        return vehicleRepository.save(vehicle);
    }

    private String generateTemporaryPassword() {
        StringBuilder password = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            password.append(CHARACTERS.charAt(RANDOM.nextInt(CHARACTERS.length())));
        }
        return password.toString();
    }
}
