package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Quote;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface QuoteRepository extends JpaRepository<Quote, UUID> {

    List<Quote> findByGarageId(UUID garageId);

    Optional<Quote> findByIdAndGarageId(UUID id, UUID garageId);

    Page<Quote> findByGarageId(UUID garageId, Pageable pageable);

    List<Quote> findByClientId(UUID clientId);

    List<Quote> findByClientIdAndGarageIdOrderByCreatedAtDesc(UUID clientId, UUID garageId);

    Optional<Quote> findByRepairOrderId(UUID repairOrderId);
}
