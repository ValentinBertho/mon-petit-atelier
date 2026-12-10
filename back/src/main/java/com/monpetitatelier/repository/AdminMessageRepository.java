package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AdminMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AdminMessageRepository extends JpaRepository<AdminMessage, UUID> {

    List<AdminMessage> findByConversationIdOrderByCreatedAtAsc(UUID conversationId);

    boolean existsByProviderMessageId(String providerMessageId);
}
