package com.monpetitatelier.service.cash;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Seul endroit qui lève le verrou posé par la base sur les encaissements (migration 088), et
 * seulement pour la transaction en cours.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CashJournalPurge {

    /** Durée de conservation légale (art. L. 102 B du livre des procédures fiscales). */
    static final int RETENTION_YEARS = 6;

    private final JdbcTemplate jdbcTemplate;

    @Transactional(propagation = Propagation.MANDATORY)
    public void allowDeletion() {
        jdbcTemplate.queryForObject("SELECT set_config('mpa.journal_purge', 'on', true)", String.class);
    }

    /** Réservé aux données fictives : atelier d'essai ou de démonstration. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteFictitiousJournal(UUID garageId) {
        allowDeletion();
        jdbcTemplate.update("DELETE FROM cash_records WHERE garage_id = ?", garageId);
        jdbcTemplate.update("DELETE FROM cash_journals WHERE garage_id = ?", garageId);
    }

    /** Journaux d'ateliers supprimés dont la dernière opération a dépassé la durée légale. */
    @Transactional
    public int purgeDeletedGarages(LocalDate today) {
        allowDeletion();
        int records = jdbcTemplate.update("""
                DELETE FROM cash_records r
                WHERE NOT EXISTS (SELECT 1 FROM garages g WHERE g.id = r.garage_id)
                  AND NOT EXISTS (SELECT 1 FROM cash_records later
                                  WHERE later.garage_id = r.garage_id AND later.operation_date >= ?)
                """, today.minusYears(RETENTION_YEARS));
        jdbcTemplate.update("""
                DELETE FROM cash_journals j
                WHERE NOT EXISTS (SELECT 1 FROM garages g WHERE g.id = j.garage_id)
                  AND NOT EXISTS (SELECT 1 FROM cash_records r WHERE r.garage_id = j.garage_id)
                """);
        return records;
    }
}
