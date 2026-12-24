package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.enums.GarageType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GarageRepository extends JpaRepository<Garage, UUID> {

    Optional<Garage> findByid(UUID id);

    Optional<Garage> findBySlug(String slug);

    boolean existsBySlug(String slug);

    boolean existsBySiret(String siret);

    /**
     * Ateliers sans position à localiser : jamais tentés, ou dont la dernière tentative est plus
     * ancienne que {@code triedBefore}. Seuls ceux qui ont au moins une ville ou un code postal.
     */
    @Query("""
            SELECT g.id FROM Garage g
            WHERE g.latitude IS NULL
              AND g.demo = false
              AND (g.city IS NOT NULL OR g.zipCode IS NOT NULL)
              AND (g.geocodedAt IS NULL OR g.geocodedAt < :triedBefore)
            ORDER BY g.geocodedAt ASC NULLS FIRST, g.createdAt ASC
            """)
    List<UUID> findIdsToGeocode(@Param("triedBefore") LocalDateTime triedBefore, Pageable pageable);

    /**
     * Ateliers que le gérant a accepté de montrer dans l'annuaire, actifs et qui prennent des
     * rendez-vous (module Agenda). {@code pattern} : motif LIKE en minuscules sur le nom ou la
     * ville ({@code %} pour tout) ; {@code city} : ville exacte en minuscules, vide pour toutes.
     */
    @Query("""
            SELECT g FROM Garage g
            WHERE g.active = true
              AND g.demo = false
              AND g.directoryListed = true
              AND EXISTS (SELECT m FROM GarageModuleEntity m
                          WHERE m.garage = g
                            AND m.module = com.monpetitatelier.entity.enums.GarageModule.BOOKING
                            AND m.enabled = true)
              AND (LOWER(g.name) LIKE :pattern OR LOWER(COALESCE(g.city, '')) LIKE :pattern)
              AND (:city = '' OR LOWER(g.city) = :city)
              AND (:anyType = true OR g.garageType = :garageType)
            ORDER BY g.name
            """)
    List<Garage> searchDirectory(@Param("pattern") String pattern,
                                 @Param("city") String city,
                                 @Param("anyType") boolean anyType,
                                 @Param("garageType") GarageType garageType);

    /**
     * Pages d'atelier à montrer dans les moteurs de recherche : ateliers actifs qui affichent au moins
     * une prestation et leurs horaires. {@code slug} vide : toutes.
     *
     * @param hiddenSlugs ateliers de démonstration
     */
    @Query("""
            SELECT g FROM Garage g
            WHERE g.active = true
              AND g.demo = false
              AND g.slug NOT IN :hiddenSlugs
              AND (:slug = '' OR g.slug = :slug)
              AND EXISTS (SELECT s FROM GarageService s WHERE s.garage = g AND s.active = true AND s.bookable = true)
              AND EXISTS (SELECT a FROM Availability a WHERE a.garage = g AND a.active = true)
            ORDER BY g.slug
            """)
    List<Garage> findIndexable(@Param("hiddenSlugs") Collection<String> hiddenSlugs, @Param("slug") String slug);

    long countByDemoTrue();

    @Query("SELECT g.id FROM Garage g WHERE g.demo = true AND g.demoExpiresAt < :now")
    List<UUID> findExpiredDemoGarageIds(@Param("now") LocalDateTime now);
}
