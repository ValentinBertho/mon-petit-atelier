package com.monpetitatelier.repository;

import com.monpetitatelier.entity.NpsResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NpsResponseRepository extends JpaRepository<NpsResponse, UUID> {
    Optional<NpsResponse> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);
    List<NpsResponse> findByCreatedAtAfterOrderByCreatedAtDesc(LocalDateTime after);

    @Modifying
    @Query("DELETE FROM NpsResponse n WHERE n.createdAt < :before")
    int deleteByCreatedAtBefore(@Param("before") LocalDateTime before);
}
