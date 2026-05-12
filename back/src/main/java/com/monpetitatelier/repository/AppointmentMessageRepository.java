package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AppointmentMessage;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AppointmentMessageRepository extends JpaRepository<AppointmentMessage, UUID> {

    List<AppointmentMessage> findByAppointmentIdOrderByCreatedAtAsc(UUID appointmentId);

    long countByAppointmentIdAndReadByClientFalse(UUID appointmentId);

    long countByAppointmentIdAndReadByGarageFalse(UUID appointmentId);

    @Modifying
    @Query("UPDATE AppointmentMessage am SET am.user = null WHERE am.user.id = :userId")
    void clearUserReference(@Param("userId") UUID userId);

    @Modifying
    @Query("UPDATE AppointmentMessage am SET am.message = '[Message supprimé - RGPD]' " +
           "WHERE am.appointment.id IN (SELECT a.id FROM Appointment a WHERE a.client.id = :clientId)")
    void anonymizeMessagesByClientId(@Param("clientId") UUID clientId);
}
