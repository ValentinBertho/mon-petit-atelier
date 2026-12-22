package com.monpetitatelier.controller;

import com.monpetitatelier.security.GarageAccessValidator;
import com.monpetitatelier.dto.request.ClientRequest;
import com.monpetitatelier.dto.response.ClientMatchResponse;
import com.monpetitatelier.dto.response.ClientResponse;
import com.monpetitatelier.dto.response.RepairOrderResponse;
import com.monpetitatelier.dto.response.QuoteResponse;
import com.monpetitatelier.dto.response.InvoiceResponse;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.service.ClientLookupService;
import com.monpetitatelier.service.ClientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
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
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class ClientController {

    private final ClientService clientService;
    private final RepairOrderRepository repairOrderRepository;
    private final QuoteRepository quoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final ClientLookupService clientLookupService;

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

    /** Au comptoir : fiches qui ressemblent à ce qui est tapé (nom, téléphone, plaque, marque). */
    @GetMapping("/lookup")
    public ResponseEntity<List<ClientMatchResponse>> lookupClients(@PathVariable UUID garageId,
                                                                   @RequestParam String q) {
        return ResponseEntity.ok(clientLookupService.lookup(garageId, q));
    }

    /** Avant de créer une fiche : même plaque, même téléphone ou même nom déjà connus de l'atelier. */
    @GetMapping("/known")
    public ResponseEntity<List<ClientMatchResponse>> knownClients(@PathVariable UUID garageId,
                                                                  @RequestParam(required = false) String name,
                                                                  @RequestParam(required = false) String phone,
                                                                  @RequestParam(required = false) String plate) {
        return ResponseEntity.ok(clientLookupService.findKnown(garageId, name, phone, plate));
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
                .companyName(blankToNull(request.getCompanyName()))
                .siren(blankToNull(request.getSiren()))
                .vatNumber(blankToNull(request.getVatNumber()))
                .notes(request.getNotes())
                .consentGiven(request.isConsentGiven())
                .emailOptOut(request.isEmailOptOut())
                .build();

        ClientService.ClientCreationResult result = clientService.createClient(garageId, client);
        ClientResponse response = mapToResponse(result.client());
        response.setWasExisting(result.wasExisting());
        HttpStatus status = result.wasExisting() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(response);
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
                .companyName(normalize(request.getCompanyName()))
                .siren(normalize(request.getSiren()))
                .vatNumber(normalize(request.getVatNumber()))
                .notes(request.getNotes())
                .consentGiven(request.isConsentGiven())
                .emailOptOut(request.isEmailOptOut())
                .build();

        Client updated = clientService.updateClient(id, garageId, client);
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @PatchMapping("/{id}/archive")
    @Transactional
    public ResponseEntity<ClientResponse> archiveClient(@PathVariable UUID garageId,
                                                        @PathVariable UUID id) {
        Client archived = clientService.archiveClient(id, garageId);
        return ResponseEntity.ok(mapToResponse(archived));
    }

    @PatchMapping("/{id}/restore")
    @Transactional
    public ResponseEntity<ClientResponse> restoreClient(@PathVariable UUID garageId,
                                                        @PathVariable UUID id) {
        Client restored = clientService.restoreClient(id, garageId);
        return ResponseEntity.ok(mapToResponse(restored));
    }

    @GetMapping("/archived")
    public ResponseEntity<List<ClientResponse>> listArchivedClients(@PathVariable UUID garageId) {
        List<Client> clients = clientService.getArchivedClients(garageId);
        List<ClientResponse> responses = clients.stream()
                .map(this::mapToArchivedResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{clientId}/repair-orders")
    public ResponseEntity<List<RepairOrderResponse>> getClientRepairOrders(@PathVariable UUID garageId,
                                                                            @PathVariable UUID clientId) {
        List<RepairOrder> repairOrders = repairOrderRepository.findByClientIdAndGarageIdOrderByCreatedAtDesc(clientId, garageId);
        List<RepairOrderResponse> responses = repairOrders.stream()
                .map(this::mapToRepairOrderResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{clientId}/quotes")
    public ResponseEntity<List<QuoteResponse>> getClientQuotes(@PathVariable UUID garageId,
                                                                @PathVariable UUID clientId) {
        List<Quote> quotes = quoteRepository.findByClientIdAndGarageIdOrderByCreatedAtDesc(clientId, garageId);
        List<QuoteResponse> responses = quotes.stream()
                .map(this::mapToQuoteResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @GetMapping("/{clientId}/invoices")
    public ResponseEntity<List<InvoiceResponse>> getClientInvoices(@PathVariable UUID garageId,
                                                                    @PathVariable UUID clientId) {
        List<Invoice> invoices = invoiceRepository.findByClientIdAndGarageIdOrderByIssueDateDesc(clientId, garageId);
        List<InvoiceResponse> responses = invoices.stream()
                .map(this::mapToInvoiceResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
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
                .companyName(client.getCompanyName())
                .siren(client.getSiren())
                .vatNumber(client.getVatNumber())
                .notes(client.getNotes())
                .vehicleCount(client.getVehicles() != null ? client.getVehicles().size() : 0)
                .createdAt(client.getCreatedAt())
                .archived(false)
                .emailOptOut(client.isEmailOptOut())
                .build();
    }

    private ClientResponse mapToArchivedResponse(Client client) {
        return ClientResponse.builder()
                .id(client.getId())
                .firstName(client.getFirstName())
                .lastName(client.getLastName())
                .email(client.getEmail())
                .phone(client.getPhone())
                .city(client.getCity())
                .vehicleCount(client.getVehicles() != null ? client.getVehicles().size() : 0)
                .createdAt(client.getCreatedAt())
                .archived(true)
                .emailOptOut(client.isEmailOptOut())
                .build();
    }

    private RepairOrderResponse mapToRepairOrderResponse(RepairOrder ro) {
        return RepairOrderResponse.builder()
                .id(ro.getId())
                .orderNumber(ro.getOrderNumber())
                .status(ro.getStatus().name())
                .description(ro.getDescription())
                .laborHours(ro.getLaborHours())
                .hourlyRate(ro.getHourlyRate())
                .totalParts(ro.getTotalParts())
                .totalLabor(ro.getTotalLabor())
                .totalAmount(ro.getTotalAmount())
                .mileageAtEntry(ro.getMileageAtEntry())
                .clientFullName(ro.getClient() != null ? ro.getClient().getFirstName() + " " + ro.getClient().getLastName() : null)
                .vehicleInfo(ro.getVehicle() != null ? ro.getVehicle().getDisplayLabel() : null)
                .createdAt(ro.getCreatedAt())
                .build();
    }

    private QuoteResponse mapToQuoteResponse(Quote q) {
        return QuoteResponse.builder()
                .id(q.getId())
                .quoteNumber(q.getQuoteNumber())
                .status(q.getStatus().name())
                .validUntil(q.getValidUntil())
                .totalHt(q.getTotalHt())
                .totalTva(q.getTotalTva())
                .totalTtc(q.getTotalTtc())
                .clientFullName(q.getClient() != null ? q.getClient().getFirstName() + " " + q.getClient().getLastName() : null)
                .vehicleInfo(q.getVehicle() != null ? q.getVehicle().getDisplayLabel() : null)
                .createdAt(q.getCreatedAt())
                .build();
    }

    private InvoiceResponse mapToInvoiceResponse(Invoice inv) {
        return InvoiceResponse.builder()
                .id(inv.getId())
                .invoiceNumber(inv.getInvoiceNumber())
                .status(inv.getStatus().name())
                .issueDate(inv.getIssueDate())
                .dueDate(inv.getDueDate())
                .totalHt(inv.getTotalHt())
                .totalTva(inv.getTotalTva())
                .totalTtc(inv.getTotalTtc())
                .clientFullName(inv.getClient() != null ? inv.getClient().getFirstName() + " " + inv.getClient().getLastName() : null)
                .repairOrderNumber(inv.getRepairOrder() != null ? inv.getRepairOrder().getOrderNumber() : null)
                .quoteNumber(inv.getQuote() != null ? inv.getQuote().getQuoteNumber() : null)
                .build();
    }

    /** Espaces retirés ; une chaîne vide reste vide, pour effacer la valeur à la modification. */
    private static String normalize(String value) {
        return value == null ? null : value.strip();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
