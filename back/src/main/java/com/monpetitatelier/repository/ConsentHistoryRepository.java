package com.monpetitatelier.repository;

import com.monpetitatelier.entity.ConsentHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ConsentHistoryRepository extends JpaRepository<ConsentHistory, UUID> {

    List<ConsentHistory> findByClientIdOrderByCreatedAtDesc(UUID clientId);
}
