package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.InspectionItemCategory;
import com.monpetitatelier.entity.enums.InspectionItemStatus;
import jakarta.persistence.*;
import lombok.*;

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

    @Column(name = "sort_order")
    @Builder.Default
    private int sortOrder = 0;

    /** Optional link to a garage service (for quote pre-filling). */
    @Column(name = "garage_service_id")
    private java.util.UUID garageServiceId;

    /** Optional link to a workshop catalog item (for quote pre-filling). */
    @Column(name = "catalog_item_id")
    private java.util.UUID catalogItemId;
}
