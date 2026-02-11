package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AppointmentMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AppointmentMessageRepository extends JpaRepository<AppointmentMessage, String> {

    List<AppointmentMessage> findByAppointmentIdOrderByCreatedAtAsc(String appointmentId);

    long countByAppointmentIdAndReadByClientFalse(String appointmentId);

    long countByAppointmentIdAndReadByGarageFalse(String appointmentId);
}
