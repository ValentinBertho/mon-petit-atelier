package com.monpetitatelier.repository;

import com.monpetitatelier.entity.CashRecord;
import com.monpetitatelier.entity.enums.CashRecordType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface CashRecordRepository extends JpaRepository<CashRecord, UUID> {

    List<CashRecord> findByGarageIdOrderBySequenceNoAsc(UUID garageId);

    List<CashRecord> findByGarageIdAndTypeOrderBySequenceNoDesc(UUID garageId, CashRecordType type);

    /** Dernière opération datée de la période, ou null s'il n'y en a pas eu. */
    @Query("SELECT MAX(r.sequenceNo) FROM CashRecord r WHERE r.garageId = :garageId "
            + "AND r.operationDate BETWEEN :from AND :to "
            + "AND r.type NOT IN (com.monpetitatelier.entity.enums.CashRecordType.OPENING, "
            + "com.monpetitatelier.entity.enums.CashRecordType.ARCHIVE)")
    Long findLastOperation(@Param("garageId") UUID garageId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
