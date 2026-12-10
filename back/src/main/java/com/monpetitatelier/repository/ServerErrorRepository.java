package com.monpetitatelier.repository;

import com.monpetitatelier.entity.ServerError;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.UUID;

public interface ServerErrorRepository extends JpaRepository<ServerError, UUID> {

    @Modifying
    @Query("DELETE FROM ServerError e WHERE e.createdAt < :before")
    int deleteByCreatedAtBefore(@Param("before") LocalDateTime before);
}
