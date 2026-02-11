package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AppointmentMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AppointmentMessageRepository extends JpaRepository<AppointmentMessage, UUID> {

    List<AppointmentMessage> findByAppointmentIdOrderByCreatedAtAsc(UUID appointmentId);

    long countByAppointmentIdAndReadByClientFalse(UUID appointmentId);

    long countByAppointmentIdAndReadByGarageFalse(UUID appointmentId);
}
