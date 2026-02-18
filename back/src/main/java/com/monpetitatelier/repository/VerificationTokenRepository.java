package com.monpetitatelier.repository;

import com.monpetitatelier.entity.VerificationToken;
import com.monpetitatelier.entity.enums.TokenType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VerificationTokenRepository extends JpaRepository<VerificationToken, UUID> {

    Optional<VerificationToken> findByToken(String token);

    @Query("SELECT vt FROM VerificationToken vt JOIN FETCH vt.user WHERE vt.token = :token")
    Optional<VerificationToken> findByTokenWithUser(@Param("token") String token);

    Optional<VerificationToken> findByUserIdAndType(UUID userId, TokenType type);

    @Modifying
    @Query("DELETE FROM VerificationToken vt WHERE vt.user.id = :userId AND vt.type = :type")
    void deleteByUserIdAndType(@Param("userId") UUID userId, @Param("type") TokenType type);

    @Modifying
    @Query("DELETE FROM VerificationToken vt WHERE vt.user.id = :userId")
    void deleteByUserId(@Param("userId") UUID userId);

    @Modifying
    @Query("DELETE FROM VerificationToken vt WHERE vt.expiryDate < :date")
    void deleteExpiredTokens(@Param("date") LocalDateTime date);
}
