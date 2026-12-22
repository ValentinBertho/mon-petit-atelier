package com.monpetitatelier.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Import d'un fichier de clients. Le fichier n'est pas gardé : seulement de quoi annuler l'import. */
@Entity
@Table(name = "client_imports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClientImport extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;

    @Column(name = "clients_created", nullable = false)
    private int clientsCreated;

    @Column(name = "vehicles_created", nullable = false)
    private int vehiclesCreated;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;
}
