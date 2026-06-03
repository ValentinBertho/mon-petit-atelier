package com.monpetitatelier.service;

import com.monpetitatelier.entity.ReminderHistory;
import com.monpetitatelier.repository.ReminderHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Idempotency guard for scheduled reminders.
 *
 * The reservation is inserted in its OWN committed transaction (REQUIRES_NEW) and backed by the
 * unique constraint {@code uq_reminder_history_type_entity}. The caller must reserve BEFORE sending:
 * only the transaction that actually inserted the row gets {@code true}; any concurrent or
 * overlapping run hits the unique violation, gets {@code false}, and skips the send. This removes
 * the previous check-then-act race that could send duplicate reminder emails.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReminderDedupService {

    private final ReminderHistoryRepository reminderHistoryRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryReserve(String reminderType, String entityType, UUID entityId) {
        try {
            reminderHistoryRepository.saveAndFlush(ReminderHistory.builder()
                    .reminderType(reminderType)
                    .entityType(entityType)
                    .entityId(entityId)
                    .build());
            return true;
        } catch (DataIntegrityViolationException e) {
            // Already reserved (by a previous run or a concurrent one) — do not send again.
            return false;
        }
    }
}
