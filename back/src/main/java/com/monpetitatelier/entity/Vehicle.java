package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.VehicleType;
import com.monpetitatelier.security.EncryptedStringConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "vehicles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Vehicle extends BaseEntity {

    @Column(name = "registration_number")
    @Convert(converter = EncryptedStringConverter.class)
    private String registrationNumber;

    @Column(name = "serial_number")
    private String serialNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false)
    @Builder.Default
    private VehicleType vehicleType = VehicleType.AUTO;

    @Column
    private String brand;

    @Column
    private String model;

    @Column
    private Integer year;

    @Column
    @Convert(converter = EncryptedStringConverter.class)
    private String vin;

    @Column(name = "fuel_type")
    private String fuelType;

    @Column
    private Integer mileage;

    @Column(name = "next_mot_date")
    private LocalDate nextMotDate;

    @Column(name = "next_service_date")
    private LocalDate nextServiceDate;

    @Column(length = 1000)
    private String notes;

    @Column(name = "archived")
    @Builder.Default
    private boolean archived = false;

    @Column(name = "archived_at")
    private LocalDateTime archivedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;
}
