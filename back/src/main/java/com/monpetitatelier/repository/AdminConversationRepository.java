package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AdminConversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AdminConversationRepository extends JpaRepository<AdminConversation, UUID> {

    @Query("SELECT c FROM AdminConversation c ORDER BY COALESCE(c.lastMessageAt, c.createdAt) DESC")
    List<AdminConversation> findAllByRecent();

    Optional<AdminConversation> findByReplyToken(String replyToken);

    List<AdminConversation> findByContactEmailIgnoreCaseOrderByLastMessageAtDesc(String contactEmail);

    List<AdminConversation> findByWorkshopRequestIdOrderByLastMessageAtDesc(UUID workshopRequestId);

    List<AdminConversation> findByGarageIdOrderByLastMessageAtDesc(UUID garageId);

    @Query("SELECT COALESCE(SUM(c.unreadCount), 0) FROM AdminConversation c WHERE c.archived = false")
    long countUnread();

    long deleteByContactEmailIgnoreCase(String contactEmail);
}
