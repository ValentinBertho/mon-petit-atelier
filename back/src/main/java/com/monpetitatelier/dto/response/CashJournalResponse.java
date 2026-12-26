package com.monpetitatelier.dto.response;

import com.monpetitatelier.service.cash.CashTotals;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/** Écran « Encaissements » : totaux d'une période, état du journal, archives produites. */
@Data
@Builder
public class CashJournalResponse {

    private LocalDate from;
    private LocalDate to;
    private String openedAt;
    /** Version du module d'encaissement, citée par l'attestation de l'éditeur. */
    private String moduleVersion;
    private int records;
    private CashTotals period;
    private CashTotals sinceOpening;
    /** Anomalies du journal ; vide = tout concorde. */
    private List<String> issues;
    private List<Archive> archives;

    public record Archive(String createdAt, LocalDate from, LocalDate to, int records, String fileName, String sha256) {
    }
}
