package com.monpetitatelier.service;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.GarageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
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
            client.setEmail(updates.getEmail());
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
}
