package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "vehicles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Vehicle extends BaseEntity {

    @Column(name = "registration_number", nullable = false)
    private String registrationNumber;

    @Column
    private String brand;

    @Column
    private String model;

    @Column
    private Integer year;

    @Column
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;
}
