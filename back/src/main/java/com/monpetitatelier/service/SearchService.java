package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.SearchResponse;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SearchService {

    private static final int MAX_RESULTS = 5;

    private final ClientRepository clientRepository;
    private final VehicleRepository vehicleRepository;
    private final RepairOrderRepository repairOrderRepository;
    private final InvoiceRepository invoiceRepository;
    private final QuoteRepository quoteRepository;

    @Transactional(readOnly = true)
    public SearchResponse search(UUID garageId, String query, boolean includeInvoices) {
        if (query == null || query.isBlank()) {
            return SearchResponse.builder()
                    .clients(List.of())
                    .vehicles(List.of())
                    .repairOrders(List.of())
                    .invoices(List.of())
                    .quotes(List.of())
                    .build();
        }

        String trimmed = query.trim();
        String lowerQuery = "%" + trimmed.toLowerCase() + "%";
        String normalizedPlate = trimmed.toUpperCase().replaceAll("[^A-Z0-9]", "");

        List<SearchResponse.ClientResult> clients = searchClients(garageId, lowerQuery);
        List<SearchResponse.VehicleResult> vehicles = searchVehicles(garageId, normalizedPlate);
        List<SearchResponse.RepairOrderResult> repairOrders = searchRepairOrders(garageId, lowerQuery);
        // Les factures ne remontent que pour le propriétaire : un mécanicien n'y a pas accès.
        List<SearchResponse.InvoiceResult> invoices = includeInvoices
                ? searchInvoices(garageId, lowerQuery)
                : List.of();
        List<SearchResponse.QuoteResult> quotes = searchQuotes(garageId, lowerQuery);

        return SearchResponse.builder()
                .clients(clients)
                .vehicles(vehicles)
                .repairOrders(repairOrders)
                .invoices(invoices)
                .quotes(quotes)
                .build();
    }

    private List<SearchResponse.ClientResult> searchClients(UUID garageId, String lowerQuery) {
        return clientRepository.searchByMultipleFields(garageId, lowerQuery.replace("%", ""))
                .stream()
                .limit(MAX_RESULTS)
                .map(c -> SearchResponse.ClientResult.builder()
                        .id(c.getId())
                        .firstName(c.getFirstName())
                        .lastName(c.getLastName())
                        .email(c.getEmail())
                        .phone(c.getPhone())
                        .build())
                .collect(Collectors.toList());
    }

    private List<SearchResponse.VehicleResult> searchVehicles(UUID garageId, String normalizedPlate) {
        if (normalizedPlate.isBlank()) return List.of();
        // Registration numbers are encrypted — load all and filter in Java (same as VehicleService.searchByPlate)
        return vehicleRepository.findByGarageId(garageId).stream()
                .filter(v -> v.getRegistrationNumber() != null &&
                        v.getRegistrationNumber().toUpperCase().replaceAll("[^A-Z0-9]", "").contains(normalizedPlate))
                .limit(MAX_RESULTS)
                .map(v -> SearchResponse.VehicleResult.builder()
                        .id(v.getId())
                        .registrationNumber(v.getRegistrationNumber())
                        .brand(v.getBrand())
                        .model(v.getModel())
                        .clientFullName(v.getClient() != null
                                ? v.getClient().getFirstName() + " " + v.getClient().getLastName()
                                : null)
                        .build())
                .collect(Collectors.toList());
    }

    private List<SearchResponse.RepairOrderResult> searchRepairOrders(UUID garageId, String lowerQuery) {
        String queryWithoutPercent = lowerQuery.replace("%", "").toUpperCase();
        return repairOrderRepository.findByGarageId(garageId).stream()
                .filter(r -> r.getOrderNumber() != null &&
                        r.getOrderNumber().toUpperCase().contains(queryWithoutPercent))
                .limit(MAX_RESULTS)
                .map(r -> SearchResponse.RepairOrderResult.builder()
                        .id(r.getId())
                        .orderNumber(r.getOrderNumber())
                        .clientFullName(r.getClient() != null
                                ? r.getClient().getFirstName() + " " + r.getClient().getLastName()
                                : null)
                        .status(r.getStatus() != null ? r.getStatus().name() : null)
                        .build())
                .collect(Collectors.toList());
    }

    private List<SearchResponse.InvoiceResult> searchInvoices(UUID garageId, String lowerQuery) {
        String queryWithoutPercent = lowerQuery.replace("%", "").toUpperCase();
        return invoiceRepository.findByGarageId(garageId).stream()
                .filter(i -> i.getInvoiceNumber() != null &&
                        i.getInvoiceNumber().toUpperCase().contains(queryWithoutPercent))
                .limit(MAX_RESULTS)
                .map(i -> SearchResponse.InvoiceResult.builder()
                        .id(i.getId())
                        .invoiceNumber(i.getInvoiceNumber())
                        .clientFullName(i.getClient() != null
                                ? i.getClient().getFirstName() + " " + i.getClient().getLastName()
                                : null)
                        .status(i.getStatus() != null ? i.getStatus().name() : null)
                        .totalTtc(i.getTotalTtc())
                        .build())
                .collect(Collectors.toList());
    }

    private List<SearchResponse.QuoteResult> searchQuotes(UUID garageId, String lowerQuery) {
        String queryWithoutPercent = lowerQuery.replace("%", "").toUpperCase();
        return quoteRepository.findByGarageId(garageId).stream()
                .filter(q -> q.getQuoteNumber() != null &&
                        q.getQuoteNumber().toUpperCase().contains(queryWithoutPercent))
                .limit(MAX_RESULTS)
                .map(q -> SearchResponse.QuoteResult.builder()
                        .id(q.getId())
                        .quoteNumber(q.getQuoteNumber())
                        .clientFullName(q.getClient() != null
                                ? q.getClient().getFirstName() + " " + q.getClient().getLastName()
                                : null)
                        .status(q.getStatus() != null ? q.getStatus().name() : null)
                        .build())
                .collect(Collectors.toList());
    }
}
