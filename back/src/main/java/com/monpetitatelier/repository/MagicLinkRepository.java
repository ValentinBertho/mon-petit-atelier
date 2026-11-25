package com.monpetitatelier.repository;

import com.monpetitatelier.entity.MagicLink;
import com.monpetitatelier.entity.enums.MagicLinkType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MagicLinkRepository extends JpaRepository<MagicLink, UUID> {
    Optional<MagicLink> findByToken(String token);
    List<MagicLink> findByLinkTypeAndTargetId(MagicLinkType linkType, UUID targetId);
    List<MagicLink> findByTargetId(UUID targetId);
    boolean existsByClientIdAndLinkTypeAndCreatedAtAfter(UUID clientId, MagicLinkType linkType, java.time.LocalDateTime after);
}
