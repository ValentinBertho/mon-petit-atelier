package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Invoice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    List<Invoice> findByGarageId(UUID garageId);

    Optional<Invoice> findByIdAndGarageId(UUID id, UUID garageId);

    Page<Invoice> findByGarageId(UUID garageId, Pageable pageable);

    List<Invoice> findByClientId(UUID clientId);

    List<Invoice> findByClientIdAndGarageIdOrderByIssueDateDesc(UUID clientId, UUID garageId);

    Optional<Invoice> findByRepairOrderId(UUID repairOrderId);

    Optional<Invoice> findByQuoteId(UUID quoteId);
}
