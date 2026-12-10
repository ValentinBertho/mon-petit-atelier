package com.monpetitatelier.repository;

import com.monpetitatelier.entity.StaffActivityDay;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.UUID;

public interface StaffActivityDayRepository extends JpaRepository<StaffActivityDay, UUID> {

    @Modifying
    @Query("DELETE FROM StaffActivityDay d WHERE d.activityDay < :before")
    int deleteByActivityDayBefore(@Param("before") LocalDate before);
}
