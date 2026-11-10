package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Availability;
import com.monpetitatelier.entity.enums.DayOfWeekFlag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AvailabilityRepository extends JpaRepository<Availability, UUID> {
    Optional<Availability> findByIdAndGarageId(UUID id, UUID garageId);


    List<Availability> findByGarageIdAndActiveTrue(UUID garageId);

    List<Availability> findByGarageIdAndDayOfWeekAndActiveTrue(UUID garageId, DayOfWeekFlag dayOfWeek);
}
