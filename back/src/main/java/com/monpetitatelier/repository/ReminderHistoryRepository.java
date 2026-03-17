package com.monpetitatelier.repository;

import com.monpetitatelier.entity.ReminderHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReminderHistoryRepository extends JpaRepository<ReminderHistory, UUID> {
    boolean existsByReminderTypeAndEntityTypeAndEntityId(String reminderType, String entityType, UUID entityId);
    Optional<ReminderHistory> findByReminderTypeAndEntityTypeAndEntityId(String reminderType, String entityType, UUID entityId);
}
