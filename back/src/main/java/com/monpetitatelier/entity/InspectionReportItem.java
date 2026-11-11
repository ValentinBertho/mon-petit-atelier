package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.InspectionItemCategory;
import com.monpetitatelier.entity.enums.InspectionItemStatus;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "inspection_report_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InspectionReportItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private InspectionReport report;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private InspectionItemCategory category;

    @Column(nullable = false, length = 200)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private InspectionItemStatus status;

    @Column(length = 500)
    private String notes;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Column(name = "include_in_quote")
    @Builder.Default
    private boolean includeInQuote = false;

    /**
     * Point marqué traité à la main par l'atelier. Sans cette date, un point ORANGE ou ROUGE reste
     * ouvert dans le carnet de santé jusqu'à ce qu'une inspection suivante le revoie.
     */
    @Column(name = "resolved_at")
    private java.time.LocalDateTime resolvedAt;

    @Column(name = "resolution_note", length = 200)
    private String resolutionNote;

    @Column(name = "sort_order")
    @Builder.Default
    private int sortOrder = 0;

    /** Linked workshop catalog items (for quote pre-filling). Multiple allowed. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "inspection_item_catalog_links",
            joinColumns = @JoinColumn(name = "inspection_item_id"))
    @Column(name = "catalog_item_id")
    @Builder.Default
    private List<UUID> catalogItemIds = new ArrayList<>();
}
