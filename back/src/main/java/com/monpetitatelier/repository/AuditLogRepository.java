package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    Page<AuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<AuditLog> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<AuditLog> findByActionContainingIgnoreCaseOrderByCreatedAtDesc(String action, Pageable pageable);

    Page<AuditLog> findByCreatedAtBetweenOrderByCreatedAtDesc(
            LocalDateTime from, LocalDateTime to, Pageable pageable);

    @Modifying
    @Query("DELETE FROM AuditLog a WHERE a.createdAt < :before")
    int deleteByCreatedAtBefore(@Param("before") LocalDateTime before);

    @Modifying
    @Query("DELETE FROM AuditLog a WHERE a.action LIKE CONCAT(:prefix, '%') AND a.createdAt < :before")
    int deleteByActionPrefixAndCreatedAtBefore(@Param("prefix") String prefix,
                                               @Param("before") LocalDateTime before);

    Page<AuditLog> findByGarageIdOrderByCreatedAtDesc(UUID garageId, Pageable pageable);

    Page<AuditLog> findByGarageIdAndActionStartingWithOrderByCreatedAtDesc(
            UUID garageId, String actionPrefix, Pageable pageable);

    @Modifying
    @Query("DELETE FROM AuditLog a WHERE a.userId = :userId")
    int deleteByUserId(@Param("userId") UUID userId);
}
