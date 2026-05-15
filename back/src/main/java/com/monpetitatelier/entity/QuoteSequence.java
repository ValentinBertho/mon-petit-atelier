package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "quote_sequences")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuoteSequence {

    @EmbeddedId
    private QuoteSequenceId id;

    @Column(name = "next_val", nullable = false)
    private int nextVal = 1;
}
