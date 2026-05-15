package com.monpetitatelier.repository;

import com.monpetitatelier.entity.QuoteSequence;
import com.monpetitatelier.entity.QuoteSequenceId;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface QuoteSequenceRepository extends JpaRepository<QuoteSequence, QuoteSequenceId> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM QuoteSequence s WHERE s.id.garageId = :garageId AND s.id.dateKey = :dateKey")
    Optional<QuoteSequence> findByGarageIdAndDateKeyForUpdate(UUID garageId, String dateKey);
}
