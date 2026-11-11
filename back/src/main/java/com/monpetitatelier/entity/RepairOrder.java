package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.RepairOrderStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "repair_orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RepairOrder extends BaseEntity {

    /** Unique par garage, pas globalement — index repair_orders_order_number_garage_uniq (migration 058). */
    @Column(name = "order_number", nullable = false)
    private String orderNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RepairOrderStatus status;

    @Column(length = 3000)
    private String description;

    @Column(length = 2000)
    private String notes;

    @Column(name = "labor_hours", precision = 5, scale = 2)
    private BigDecimal laborHours;

    @Column(name = "hourly_rate", precision = 10, scale = 2)
    private BigDecimal hourlyRate;

    @Column(name = "total_parts", precision = 10, scale = 2)
    private BigDecimal totalParts;

    @Column(name = "total_labor", precision = 10, scale = 2)
    private BigDecimal totalLabor;

    @Column(name = "total_amount", precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "mileage_at_entry")
    private Integer mileageAtEntry;

    @Column(name = "mileage_at_exit")
    private Integer mileageAtExit;

    /** Pièce attendue (référence ou désignation) quand l'OR est en attente de pièces. */
    @Column(name = "awaited_part", length = 200)
    private String awaitedPart;

    @Column(name = "part_supplier", length = 120)
    private String partSupplier;

    @Column(name = "part_expected_date")
    private java.time.LocalDate partExpectedDate;

    /** Next CT date set at entry — propagated to the vehicle. */
    @Column(name = "next_mot_date")
    private java.time.LocalDate nextMotDate;

    /** Next service/revision date set at entry — propagated to the vehicle. */
    @Column(name = "next_service_date")
    private java.time.LocalDate nextServiceDate;

    @Column(name = "client_signature_url", columnDefinition = "TEXT")
    private String clientSignatureUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mechanic_id")
    private User mechanic;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id")
    private Appointment appointment;

    @OneToMany(mappedBy = "repairOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<RepairOrderLine> lines = new ArrayList<>();
}
