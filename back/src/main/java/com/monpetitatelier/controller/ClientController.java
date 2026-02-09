package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.ClientRequest;
import com.monpetitatelier.dto.response.ClientResponse;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.service.ClientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/clients")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClientController {

    private final ClientService clientService;

    @GetMapping
    public ResponseEntity<Page<ClientResponse>> listClients(@PathVariable UUID garageId,
                                                            @RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        Page<Client> clients = clientService.getClients(garageId, PageRequest.of(page, size));
        Page<ClientResponse> responses = clients.map(this::mapToResponse);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/search")
    public ResponseEntity<List<ClientResponse>> searchClients(@PathVariable UUID garageId,
                                                              @RequestParam String q) {
        List<Client> clients = clientService.searchClients(garageId, q);
        List<ClientResponse> responses = clients.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ClientResponse> getClient(@PathVariable UUID garageId,
                                                    @PathVariable UUID id) {
        Client client = clientService.getClientById(id, garageId);
        return ResponseEntity.ok(mapToResponse(client));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<ClientResponse> createClient(@PathVariable UUID garageId,
                                                       @Valid @RequestBody ClientRequest request) {
        Client client = Client.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .phone(request.getPhone())
                .addressLine1(request.getAddressLine1())
                .zipCode(request.getZipCode())
                .city(request.getCity())
                .notes(request.getNotes())
                .consentGiven(request.isConsentGiven())
                .build();

        Client saved = clientService.createClient(garageId, client);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<ClientResponse> updateClient(@PathVariable UUID garageId,
                                                       @PathVariable UUID id,
                                                       @Valid @RequestBody ClientRequest request) {
        Client client = Client.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .phone(request.getPhone())
                .addressLine1(request.getAddressLine1())
                .zipCode(request.getZipCode())
                .city(request.getCity())
                .notes(request.getNotes())
                .consentGiven(request.isConsentGiven())
                .build();

        Client updated = clientService.updateClient(id, garageId, client);
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteClient(@PathVariable UUID garageId,
                                             @PathVariable UUID id) {
        clientService.deleteClient(id, garageId);
        return ResponseEntity.noContent().build();
    }

    private ClientResponse mapToResponse(Client client) {
        return ClientResponse.builder()
                .id(client.getId())
                .firstName(client.getFirstName())
                .lastName(client.getLastName())
                .email(client.getEmail())
                .phone(client.getPhone())
                .addressLine1(client.getAddressLine1())
                .zipCode(client.getZipCode())
                .city(client.getCity())
                .notes(client.getNotes())
                .vehicleCount(client.getVehicles() != null ? client.getVehicles().size() : 0)
                .createdAt(client.getCreatedAt())
                .build();
    }
}
