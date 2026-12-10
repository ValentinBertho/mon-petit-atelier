package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AdminTag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AdminTagRepository extends JpaRepository<AdminTag, UUID> {
    Optional<AdminTag> findByNameIgnoreCase(String name);
    List<AdminTag> findAllByOrderByNameAsc();
}
