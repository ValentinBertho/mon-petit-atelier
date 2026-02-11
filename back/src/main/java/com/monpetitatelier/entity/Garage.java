package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.GarageType;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "garages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Garage extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @Column(name = "siret", unique = true)
    private String siret;

    @Column(name = "address_line1")
    private String addressLine1;

    @Column(name = "address_line2")
    private String addressLine2;

    @Column(name = "zip_code")
    private String zipCode;

    @Column
    private String city;

    @Column
    private String phone;

    @Column
    private String email;

    @Column(length = 2000)
    private String description;

    @Column(name = "slug", unique = true, nullable = false)
    private String slug;

    @Column(name = "logo_url")
    private String logoUrl;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "garage_type", nullable = false)
    @Builder.Default
    private GarageType garageType = GarageType.AUTO;

    @Column(name = "subscription_plan")
    private String subscriptionPlan;

    @OneToMany(mappedBy = "garage", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<User> users = new ArrayList<>();

    @OneToMany(mappedBy = "garage", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<GarageService> services = new ArrayList<>();

    @OneToMany(mappedBy = "garage", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Availability> availabilities = new ArrayList<>();

    @OneToMany(mappedBy = "garage", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ClosureDay> closureDays = new ArrayList<>();

    @ManyToMany(mappedBy = "garages", fetch = FetchType.LAZY)
    @Builder.Default
    private Set<Client> clients = new HashSet<>();
}
