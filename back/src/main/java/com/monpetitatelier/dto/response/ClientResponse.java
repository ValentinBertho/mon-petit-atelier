package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClientResponse {

    private UUID id;

    private String firstName;

    private String lastName;

    private String email;

    private String phone;

    private String addressLine1;

    private String zipCode;

    private String city;

    private String companyName;

    private String siren;

    private String vatNumber;

    private String notes;

    private int vehicleCount;

    private LocalDateTime createdAt;

    private boolean wasExisting;

    private boolean archived;

    private LocalDateTime archivedAt;

    private boolean emailOptOut;
}
