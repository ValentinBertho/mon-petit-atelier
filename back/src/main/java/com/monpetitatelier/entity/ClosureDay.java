package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "closure_days")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClosureDay extends BaseEntity {

    @Column(name = "closure_date", nullable = false)
    private LocalDate closureDate;

    @Column
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;
}
