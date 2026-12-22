package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.CashRecordType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Une ligne du journal des encaissements : ajoutée une fois, jamais modifiée. {@code content} porte
 * le détail de l'opération et {@code hash} le scelle avec l'empreinte de la ligne précédente.
 */
@Entity
@Immutable
@Table(name = "cash_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CashRecord extends BaseEntity {

    /** Simple identifiant, sans relation : le journal survit à la suppression de l'atelier. */
    @Column(name = "garage_id", nullable = false)
    private UUID garageId;

    @Column(name = "sequence_no", nullable = false)
    private long sequenceNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "record_type", nullable = false, length = 20)
    private CashRecordType type;

    /** Date d'émission de la facture ou d'encaissement du règlement. */
    @Column(name = "operation_date", nullable = false)
    private LocalDate operationDate;

    /** Facture ou règlement d'origine. */
    @Column(name = "source_id")
    private UUID sourceId;

    @Column(name = "content", nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "previous_hash", nullable = false, length = 64)
    private String previousHash;

    @Column(name = "hash", nullable = false, length = 64)
    private String hash;
}
