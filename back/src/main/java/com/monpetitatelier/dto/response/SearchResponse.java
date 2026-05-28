package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchResponse {

    private List<ClientResult> clients;
    private List<VehicleResult> vehicles;
    private List<RepairOrderResult> repairOrders;
    private List<InvoiceResult> invoices;
    private List<QuoteResult> quotes;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClientResult {
        private UUID id;
        private String firstName;
        private String lastName;
        private String email;
        private String phone;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleResult {
        private UUID id;
        private String registrationNumber;
        private String brand;
        private String model;
        private String clientFullName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RepairOrderResult {
        private UUID id;
        private String orderNumber;
        private String clientFullName;
        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvoiceResult {
        private UUID id;
        private String invoiceNumber;
        private String clientFullName;
        private String status;
        private BigDecimal totalTtc;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuoteResult {
        private UUID id;
        private String quoteNumber;
        private String clientFullName;
        private String status;
    }
}
