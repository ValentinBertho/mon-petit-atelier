package com.monpetitatelier.repository;

import com.monpetitatelier.entity.UserFeedback;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface UserFeedbackRepository extends JpaRepository<UserFeedback, UUID> {
    List<UserFeedback> findTop200ByOrderByCreatedAtDesc();
    List<UserFeedback> findTop200ByStatusOrderByCreatedAtDesc(String status);
    long countByStatus(String status);
    long countByGarageIdAndStatusNot(UUID garageId, String status);

    @Modifying
    @Query("DELETE FROM UserFeedback f WHERE f.status = 'DONE' AND f.handledAt < :before")
    int purgeHandledBefore(@Param("before") LocalDateTime before);
}
