package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AdminGarageReminder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AdminGarageReminderRepository extends JpaRepository<AdminGarageReminder, UUID> {
    List<AdminGarageReminder> findByGarageIdOrderByDueDateAsc(UUID garageId);
    Optional<AdminGarageReminder> findByIdAndGarageId(UUID id, UUID garageId);
    List<AdminGarageReminder> findByDoneAtIsNullAndDueDateLessThanEqualOrderByDueDateAsc(LocalDate day);
}
