package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/**
 * Tête du journal des encaissements d'un atelier : dernière ligne écrite. Sert de verrou à
 * l'écriture, et révèle des lignes retirées à la fin du journal.
 */
@Entity
@Table(name = "cash_journals")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CashJournal {

    @Id
    @Column(name = "garage_id")
    private UUID garageId;

    @Column(name = "last_sequence", nullable = false)
    private long lastSequence;

    @Column(name = "last_hash", nullable = false, length = 64)
    private String lastHash;
}
