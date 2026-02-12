package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Availability;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.DayOfWeekFlag;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.exception.SlotNotAvailableException;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.AvailabilityRepository;
import com.monpetitatelier.repository.ClosureDayRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.GarageServiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final AvailabilityRepository availabilityRepository;
    private final ClosureDayRepository closureDayRepository;
    private final GarageRepository garageRepository;
    private final GarageServiceRepository garageServiceRepository;

    public record TimeSlot(LocalDateTime startTime, LocalDateTime endTime) {}

    public List<TimeSlot> getAvailableSlots(UUID garageId, LocalDate date, UUID serviceId) {
        // 1. Check if date is a closure day
        if (closureDayRepository.existsByGarageIdAndClosureDate(garageId, date)) {
            return List.of();
        }

        // 2. Get day of week and find availabilities for that day
        DayOfWeekFlag dayFlag = mapDayOfWeek(date.getDayOfWeek());
        List<Availability> availabilities = availabilityRepository
                .findByGarageIdAndDayOfWeekAndActiveTrue(garageId, dayFlag);

        if (availabilities.isEmpty()) {
            return List.of();
        }

        // 3. Get the service to know duration
        GarageService service = garageServiceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("GarageService", "id", serviceId));
        int durationMinutes = service.getDurationMinutes();

        // 4. For each availability, generate slots from startTime to endTime with service duration
        List<TimeSlot> allSlots = new ArrayList<>();
        for (Availability availability : availabilities) {
            LocalTime slotStart = availability.getStartTime();
            LocalTime slotEnd = availability.getEndTime();

            while (!slotStart.plusMinutes(durationMinutes).isAfter(slotEnd)) {
                LocalDateTime start = LocalDateTime.of(date, slotStart);
                LocalDateTime end = start.plusMinutes(durationMinutes);
                allSlots.add(new TimeSlot(start, end));
                slotStart = slotStart.plusMinutes(durationMinutes);
            }
        }

        // 5. Get existing appointments for that date (non-cancelled)
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime dayEnd = date.atTime(LocalTime.MAX);
        List<Appointment> existingAppointments = appointmentRepository
                .findOverlapping(garageId, dayStart, dayEnd);

        // 6. Filter out slots that overlap with existing appointments
        List<TimeSlot> availableSlots = new ArrayList<>();
        for (TimeSlot slot : allSlots) {
            boolean overlaps = existingAppointments.stream().anyMatch(appointment ->
                    slot.startTime().isBefore(appointment.getEndTime()) &&
                    slot.endTime().isAfter(appointment.getStartTime())
            );
            if (!overlaps) {
                availableSlots.add(slot);
            }
        }

        return availableSlots;
    }

    @Transactional
    public Appointment createAppointment(UUID garageId, Appointment appointment) {
        // Validate appointment is not in the past
        if (appointment.getStartTime().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Cannot create appointment in the past");
        }

        // Validate slot is available (no overlap with existing non-cancelled appointments)
        List<Appointment> overlapping = appointmentRepository.findOverlapping(
                garageId,
                appointment.getStartTime(),
                appointment.getEndTime()
        );

        if (!overlapping.isEmpty()) {
            throw new SlotNotAvailableException("The selected time slot is not available");
        }

        appointment.setStatus(AppointmentStatus.PENDING);
        return appointmentRepository.save(appointment);
    }

    @Transactional
    public Appointment confirmAppointment(UUID id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        return appointmentRepository.save(appointment);
    }

    @Transactional
    public Appointment startAppointment(UUID id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
        appointment.setStatus(AppointmentStatus.IN_PROGRESS);
        return appointmentRepository.save(appointment);
    }

    @Transactional
    public Appointment completeAppointment(UUID id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
        appointment.setStatus(AppointmentStatus.COMPLETED);
        return appointmentRepository.save(appointment);
    }

    @Transactional
    public Appointment cancelAppointment(UUID id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
        appointment.setStatus(AppointmentStatus.CANCELLED);
        return appointmentRepository.save(appointment);
    }

    public Appointment getAppointmentById(UUID id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
    }

    public List<Appointment> getAppointmentsByGarage(UUID garageId, LocalDate date) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.atTime(LocalTime.MAX);
        return appointmentRepository.findByGarageIdAndStartTimeBetween(garageId, start, end);
    }

    public List<Appointment> getAppointmentsByGarageAndWeek(UUID garageId, LocalDate weekStart) {
        LocalDateTime start = weekStart.atStartOfDay();
        LocalDateTime end = weekStart.plusDays(7).atStartOfDay().minusNanos(1);
        return appointmentRepository.findByGarageIdAndStartTimeBetween(garageId, start, end);
    }

    public List<Appointment> getAppointmentsByClient(UUID clientId) {
        return appointmentRepository.findByClientId(clientId);
    }

    @Transactional
    public void deleteAppointment(UUID id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
        appointmentRepository.delete(appointment);
    }

    private DayOfWeekFlag mapDayOfWeek(DayOfWeek dayOfWeek) {
        return switch (dayOfWeek) {
            case MONDAY -> DayOfWeekFlag.MONDAY;
            case TUESDAY -> DayOfWeekFlag.TUESDAY;
            case WEDNESDAY -> DayOfWeekFlag.WEDNESDAY;
            case THURSDAY -> DayOfWeekFlag.THURSDAY;
            case FRIDAY -> DayOfWeekFlag.FRIDAY;
            case SATURDAY -> DayOfWeekFlag.SATURDAY;
            case SUNDAY -> DayOfWeekFlag.SUNDAY;
        };
    }
}
