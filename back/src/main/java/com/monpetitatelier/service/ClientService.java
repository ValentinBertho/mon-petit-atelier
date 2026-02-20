package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.CheckClientResponse;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.GarageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ClientService {

    private final ClientRepository clientRepository;
    private final GarageRepository garageRepository;

    @Transactional
    public Client createClient(UUID garageId, Client client) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        String email = client.getEmail();
        if (email != null && !email.isBlank()
                && clientRepository.findByGarageIdAndEmailIgnoreCase(garageId, email.trim()).isPresent()) {
            throw new ConflictException("Un client avec cet email existe déjà dans ce garage.");
        }

        client.getGarages().add(garage);
        return clientRepository.save(client);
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
    public void deleteClient(UUID id, UUID garageId) {
        Client client = getClientById(id, garageId);
        clientRepository.delete(client);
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
