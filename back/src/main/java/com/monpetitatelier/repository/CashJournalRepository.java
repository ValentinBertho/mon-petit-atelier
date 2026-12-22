package com.monpetitatelier.repository;

import com.monpetitatelier.entity.CashJournal;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CashJournalRepository extends JpaRepository<CashJournal, UUID> {

    @Modifying
    @Query(value = "INSERT INTO cash_journals (garage_id, last_sequence, last_hash) VALUES (:garageId, 0, :hash) "
            + "ON CONFLICT DO NOTHING", nativeQuery = true)
    void createIfAbsent(@Param("garageId") UUID garageId, @Param("hash") String hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM CashJournal j WHERE j.garageId = :garageId")
    Optional<CashJournal> findForUpdate(@Param("garageId") UUID garageId);
}
