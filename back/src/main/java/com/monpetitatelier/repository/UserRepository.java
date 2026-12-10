package com.monpetitatelier.repository;

import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmail(String email);

    List<User> findByGarageIdAndRole(UUID garageId, UserRole role);

    Optional<User> findByIdAndGarageIdAndRole(UUID id, UUID garageId, UserRole role);

    List<User> findByGarageId(UUID garageId);
}
