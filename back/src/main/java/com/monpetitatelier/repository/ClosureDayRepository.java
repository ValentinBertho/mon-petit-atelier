package com.monpetitatelier.repository;

import com.monpetitatelier.entity.ClosureDay;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface ClosureDayRepository extends JpaRepository<ClosureDay, UUID> {

    List<ClosureDay> findByGarageId(UUID garageId);

    List<ClosureDay> findByGarageIdAndClosureDateBetween(UUID garageId, LocalDate start, LocalDate end);

    boolean existsByGarageIdAndClosureDate(UUID garageId, LocalDate date);
}
