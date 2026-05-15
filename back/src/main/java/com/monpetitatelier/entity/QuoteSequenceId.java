package com.monpetitatelier.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.UUID;

@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuoteSequenceId implements Serializable {

    @Column(name = "garage_id")
    private UUID garageId;

    @Column(name = "date_key", length = 8)
    private String dateKey;
}
