package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "clients")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Client extends BaseEntity {

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    @Column
    private String email;

    @Column
    private String phone;

    @Column(name = "address_line1")
    private String addressLine1;

    @Column(name = "zip_code")
    private String zipCode;

    @Column
    private String city;

    @Column(length = 1000)
    private String notes;

    @Column(name = "consent_given")
    private boolean consentGiven;

    // New many-to-many relationship with Garage
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "client_garages",
            joinColumns = @JoinColumn(name = "client_id"),
            inverseJoinColumns = @JoinColumn(name = "garage_id")
    )
    @Builder.Default
    private Set<Garage> garages = new HashSet<>();

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @OneToMany(mappedBy = "client", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Vehicle> vehicles = new ArrayList<>();
}
