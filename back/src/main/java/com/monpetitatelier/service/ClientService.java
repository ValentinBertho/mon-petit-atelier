package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.CheckClientResponse;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.MagicLinkType;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClientService {

    private final ClientRepository clientRepository;
    private final GarageRepository garageRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final MagicLinkService magicLinkService;
    private final EmailService emailService;

    public record ClientCreationResult(Client client, boolean wasExisting) {}

    @Transactional
    public ClientCreationResult createClient(UUID garageId, Client client) {

        log.info("Client creation for {}", client.getEmail());

        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        String email = client.getEmail();

        // Case 1: email already in this garage → return existing client as-is
        if (email != null && !email.isBlank()) {
            Optional<Client> inGarage = clientRepository.findByGarageIdAndEmailIgnoreCase(garageId, email.trim());
            if (inGarage.isPresent()) {
                return new ClientCreationResult(inGarage.get(), true);
            }

            // Case 2: email exists globally (other garage) → associate to this garage
            Optional<Client> global = clientRepository.findByEmail(email.trim());
            if (global.isPresent()) {
                Client existing = global.get();
                if (!existing.getGarages().contains(garage)) {
                    existing.getGarages().add(garage);
                    existing = clientRepository.save(existing);
                }
                return new ClientCreationResult(existing, true);
            }
        }

        // Case 3: brand new client → create + user account + welcome email
        client.getGarages().add(garage);
        Client saved = clientRepository.save(client);
        if (email != null && !email.isBlank()) {
            createUserAccountForClient(saved);
        }
        return new ClientCreationResult(saved, false);
    }

    private void createUserAccountForClient(Client client) {
        Optional<User> existingUser = userRepository.findByEmail(client.getEmail());
        if (existingUser.isPresent()) {
            client.setUser(existingUser.get());
            clientRepository.save(client);
            return;
        }
        User newUser = User.builder()
                .email(client.getEmail())
                .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                .firstName(client.getFirstName())
                .lastName(client.getLastName())
                .phone(client.getPhone())
                .role(UserRole.CLIENT)
                .enabled(true)
                .build();
        User savedUser = userRepository.save(newUser);
        client.setUser(savedUser);
        clientRepository.save(client);

        log.info("[CLIENT] Client created {}", client.getEmail());

        try {
            Garage garage = client.getGarages().stream().findFirst().orElse(null);
            String garageName = garage != null ? garage.getName() : "votre garage";
            String magicLinkUrl = magicLinkService.createMagicLink(
                    MagicLinkType.WELCOME, client.getId(), client, garage, 48);
            emailService.sendClientWelcomeEmail(client.getEmail(), client.getFirstName(), garageName, magicLinkUrl);
        } catch (Exception ex) {
            log.error("[CLIENT] Failed to send welcome email for {}", client.getEmail(), ex);
        }
    }

    public Client getClientById(UUID id, UUID garageId) {
        return clientRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", id));
    }

    public Page<Client> getClients(UUID garageId, Pageable pageable) {
        return clientRepository.findByGarageId(garageId, pageable);
    }

    public List<Client> searchClients(UUID garageId, String query) {
        return clientRepository.findByGarageIdAndLastNameContainingIgnoreCase(garageId, query);
    }

    @Transactional
    public Client updateClient(UUID id, UUID garageId, Client updates) {
        Client client = getClientById(id, garageId);

        if (updates.getFirstName() != null) {
            client.setFirstName(updates.getFirstName());
        }
        if (updates.getLastName() != null) {
            client.setLastName(updates.getLastName());
        }
        if (updates.getEmail() != null) {
            String email = updates.getEmail();
            if (!email.isBlank()) {
                Optional<Client> existing = clientRepository.findByGarageIdAndEmailIgnoreCase(garageId, email.trim());
                if (existing.isPresent() && !existing.get().getId().equals(client.getId())) {
                    throw new ConflictException("Un client avec cet email existe déjà dans ce garage.");
                }
            }
            client.setEmail(email);
        }
        if (updates.getPhone() != null) {
            client.setPhone(updates.getPhone());
        }
        if (updates.getAddressLine1() != null) {
            client.setAddressLine1(updates.getAddressLine1());
        }
        if (updates.getZipCode() != null) {
            client.setZipCode(updates.getZipCode());
        }
        if (updates.getCity() != null) {
            client.setCity(updates.getCity());
        }
        if (updates.getNotes() != null) {
            client.setNotes(updates.getNotes());
        }
        client.setEmailOptOut(updates.isEmailOptOut());

        return clientRepository.save(client);
    }

    public java.util.Optional<Client> findByEmailAndGarageId(String email, UUID garageId) {
        return clientRepository.findByGarageId(garageId).stream()
                .filter(c -> email.equalsIgnoreCase(c.getEmail()))
                .findFirst();
    }

    public java.util.Optional<Client> findByEmail(String email) {
        return clientRepository.findAll().stream()
                .filter(c -> email != null && email.equalsIgnoreCase(c.getEmail()))
                .findFirst();
    }

    @Transactional
    public Client associateGarageToClient(UUID clientId, UUID garageId) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", clientId));
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        // Add garage if not already associated
        if (!client.getGarages().contains(garage)) {
            client.getGarages().add(garage);
            client = clientRepository.save(client);
        }
        return client;
    }

    @Transactional
    public Client archiveClient(UUID id, UUID garageId) {
        Client client = getClientById(id, garageId);
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        client.getArchivedByGarages().add(garage);
        return clientRepository.save(client);
    }

    @Transactional
    public Client restoreClient(UUID id, UUID garageId) {
        // Use findByIdAndGarageId since the client IS in this garage but archived
        Client client = clientRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", id));
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        client.getArchivedByGarages().remove(garage);
        return clientRepository.save(client);
    }

    public List<Client> getArchivedClients(UUID garageId) {
        return clientRepository.findArchivedByGarageId(garageId);
    }

    public CheckClientResponse checkClientExists(String email, String phone, String registrationNumber) {
        Client client = null;

        // Try to find client by email first
        if (email != null && !email.isBlank()) {
            Optional<Client> byEmail = clientRepository.findByEmail(email);
            if (byEmail.isPresent()) {
                client = byEmail.get();
            }
        }

        // If not found by email, try by phone
        if (client == null && phone != null && !phone.isBlank()) {
            Optional<Client> byPhone = clientRepository.findByPhone(phone);
            if (byPhone.isPresent()) {
                client = byPhone.get();
            }
        }

        // If still not found, try by vehicle registration number
        if (client == null && registrationNumber != null && !registrationNumber.isBlank()) {
            Optional<Client> byPlate = clientRepository.findByVehicleRegistrationNumber(registrationNumber);
            if (byPlate.isPresent()) {
                client = byPlate.get();
            }
        }

        // Client not found
        if (client == null) {
            return CheckClientResponse.builder()
                    .exists(false)
                    .hasUserAccount(false)
                    .hasPassword(false)
                    .message("Nouveau client - un compte sera créé lors de la réservation")
                    .build();
        }

        // Client found, check if has user account
        boolean hasUserAccount = client.getUser() != null;
        boolean hasPassword = hasUserAccount && client.getUser().getPassword() != null
                && !client.getUser().getPassword().isEmpty();

        String message;
        if (!hasUserAccount) {
            message = "Client trouvé - un email de première connexion sera envoyé";
        } else if (hasPassword) {
            message = "Compte existant - veuillez vous connecter pour prendre rendez-vous";
        } else {
            message = "Compte créé mais mot de passe non défini - un email de configuration sera envoyé";
        }

        return CheckClientResponse.builder()
                .exists(true)
                .clientId(client.getId())
                .hasUserAccount(hasUserAccount)
                .hasPassword(hasPassword)
                .message(message)
                .build();
    }
}
