package com.monpetitatelier.repository;

import com.monpetitatelier.entity.EmailQueue;
import com.monpetitatelier.entity.enums.EmailQueueStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface EmailQueueRepository extends JpaRepository<EmailQueue, UUID> {
    List<EmailQueue> findByStatusAndAttemptsLessThan(EmailQueueStatus status, int maxAttempts, Pageable pageable);
    List<EmailQueue> findByStatusAndAttemptsLessThan(EmailQueueStatus status, int maxAttempts);
    List<EmailQueue> findByGarageIdOrderByCreatedAtDesc(UUID garageId, Pageable pageable);
    List<EmailQueue> findTop50ByGarageIdOrderByCreatedAtDesc(UUID garageId);
    List<EmailQueue> findTop50ByOrderByCreatedAtDesc();

    @Modifying
    @Query("DELETE FROM EmailQueue e WHERE e.status IN ('SENT', 'FAILED') AND e.createdAt < :before")
    int deleteByStatusInAndCreatedAtBefore(@Param("before") LocalDateTime before);
}
