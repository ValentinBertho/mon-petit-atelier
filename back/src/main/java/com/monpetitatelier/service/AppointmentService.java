package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Availability;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.SlotReservation;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.DayOfWeekFlag;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.exception.SlotNotAvailableException;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.AvailabilityRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.GarageServiceRepository;
import com.monpetitatelier.repository.SlotReservationRepository;
import com.monpetitatelier.util.WorkshopClock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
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
@Slf4j
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final AvailabilityRepository availabilityRepository;
    private final ClosureDayService closureDayService;
    private final GarageRepository garageRepository;
    private final GarageServiceRepository garageServiceRepository;
    private final SlotReservationRepository slotReservationRepository;

    public record TimeSlot(LocalDateTime startTime, LocalDateTime endTime) {}

    public record NearestSlot(LocalDate date, LocalDateTime startTime, LocalDateTime endTime) {}

    /** Rendez-vous d'une réservation en ligne. {@code created} est faux si ce même code l'avait déjà créé. */
    public record OnlineBooking(Appointment appointment, boolean created) {}

    /**
     * Get available slots for a given date, respecting concurrent capacity and active holds.
     */
    public List<TimeSlot> getAvailableSlots(UUID garageId, LocalDate date, UUID serviceId) {
        // 1. Check if date is a closure day
        if (closureDayService.isClosed(garageId, date)) {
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
                .filter(s -> s.getDurationMinutes() != null)
                .orElseThrow(() -> new ResourceNotFoundException("GarageService", "id", serviceId));
        int durationMinutes = service.getDurationMinutes();

        // 4. For each availability window, generate slots and filter by capacity
        // Use a LinkedHashSet to deduplicate slots with the same startTime across overlapping windows
        java.util.LinkedHashMap<LocalDateTime, TimeSlot> slotMap = new java.util.LinkedHashMap<>();
        LocalDateTime now = LocalDateTime.now();

        for (Availability availability : availabilities) {
            // En date et heure : une LocalTime repasse à 00:00 après minuit, et la boucle ne finirait jamais
            // pour un atelier ouvert jusqu'à 23:30.
            LocalDateTime start = LocalDateTime.of(date, availability.getStartTime());
            LocalDateTime closing = LocalDateTime.of(date, availability.getEndTime());
            int maxConcurrent = availability.getMaxConcurrentAppointments();

            while (!start.plusMinutes(durationMinutes).isAfter(closing)) {
                LocalDateTime end = start.plusMinutes(durationMinutes);

                // Un créneau déjà commencé ne peut plus être réservé (createAppointment le refuse)
                if (start.isAfter(WorkshopClock.now()) && !slotMap.containsKey(start)) {
                    long confirmed = appointmentRepository.countOverlapping(garageId, start, end);
                    long held = slotReservationRepository.countActiveHolds(garageId, start, end, now);
                    if ((confirmed + held) < maxConcurrent) {
                        slotMap.put(start, new TimeSlot(start, end));
                    }
                }

                start = start.plusMinutes(durationMinutes);
            }
        }

        return new ArrayList<>(slotMap.values());
    }

    /** Vrai si le créneau fait partie de ceux proposés au client pour cette prestation. */
    public boolean isSlotOffered(UUID garageId, LocalDateTime startTime, UUID serviceId) {
        return getAvailableSlots(garageId, startTime.toLocalDate(), serviceId).stream()
                .anyMatch(slot -> slot.startTime().equals(startTime));
    }

    /** Le créneau de cette réservation est-il encore à prendre, si l'on ne compte que qui est arrivé avant ? */
    public boolean isStillFreeFor(SlotReservation reservation) {
        return hasRoom(reservation, slotReservationRepository.countOlderActiveHolds(reservation.getGarageId(),
                reservation.getStartTime(), reservation.getEndTime(), LocalDateTime.now(),
                reservation.getSessionToken(), reservation.getCreatedAt()));
    }

    /** Idem pour une réservation expirée que l'on prolonge : quelqu'un a pu retenir le créneau entre-temps. */
    public boolean canBeRenewed(SlotReservation reservation) {
        return hasRoom(reservation, slotReservationRepository.countActiveHoldsExcludingToken(reservation.getGarageId(),
                reservation.getStartTime(), reservation.getEndTime(), LocalDateTime.now(),
                reservation.getSessionToken()));
    }

    private boolean hasRoom(SlotReservation reservation, long held) {
        LocalDateTime start = reservation.getStartTime();
        UUID garageId = reservation.getGarageId();
        return start.isAfter(WorkshopClock.now())
                && !closureDayService.isClosed(garageId, start.toLocalDate())
                && appointmentRepository.countOverlapping(garageId, start, reservation.getEndTime()) + held
                        < capacityOf(garageId, start, reservation.getEndTime());
    }

    /**
     * Check if a specific slot has remaining capacity (for hold validation).
     */
    public boolean isSlotAvailable(UUID garageId, LocalDateTime startTime, LocalDateTime endTime) {
        if (closureDayService.isClosed(garageId, startTime.toLocalDate())) {
            return false;
        }

        LocalDateTime now = LocalDateTime.now();
        long confirmed = appointmentRepository.countOverlapping(garageId, startTime, endTime);
        long held = slotReservationRepository.countActiveHolds(garageId, startTime, endTime, now);
        return (confirmed + held) < capacityOf(garageId, startTime, endTime);
    }

    /** Rendez-vous acceptés en même temps sur ce créneau : ceux de la plage d'ouverture qui le contient, sinon un seul. */
    private int capacityOf(UUID garageId, LocalDateTime startTime, LocalDateTime endTime) {
        LocalDate date = startTime.toLocalDate();

        DayOfWeekFlag dayFlag = mapDayOfWeek(date.getDayOfWeek());
        List<Availability> availabilities = availabilityRepository
                .findByGarageIdAndDayOfWeekAndActiveTrue(garageId, dayFlag);

        // Find the availability window that contains this slot
        for (Availability availability : availabilities) {
            LocalDateTime windowStart = LocalDateTime.of(date, availability.getStartTime());
            LocalDateTime windowEnd = LocalDateTime.of(date, availability.getEndTime());
            if (!startTime.isBefore(windowStart) && !endTime.isAfter(windowEnd)) {
                return availability.getMaxConcurrentAppointments();
            }
        }
        return 1;
    }

    /**
     * Find the nearest available slots around a requested date.
     * Searches forward and backward up to searchWindowDays days.
     */
    public List<NearestSlot> getNearestAvailableSlots(UUID garageId, LocalDate requestedDate,
                                                       UUID serviceId, int maxResults, int searchWindowDays) {
        List<NearestSlot> results = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (int offset = 1; offset <= searchWindowDays && results.size() < maxResults; offset++) {
            // Check forward
            LocalDate forward = requestedDate.plusDays(offset);
            List<TimeSlot> forwardSlots = getAvailableSlots(garageId, forward, serviceId);
            for (TimeSlot slot : forwardSlots) {
                if (results.size() >= maxResults) break;
                results.add(new NearestSlot(forward, slot.startTime(), slot.endTime()));
            }

            // Check backward (only if in the future)
            if (results.size() < maxResults) {
                LocalDate backward = requestedDate.minusDays(offset);
                if (!backward.isBefore(today)) {
                    List<TimeSlot> backwardSlots = getAvailableSlots(garageId, backward, serviceId);
                    for (TimeSlot slot : backwardSlots) {
                        if (results.size() >= maxResults) break;
                        results.add(new NearestSlot(backward, slot.startTime(), slot.endTime()));
                    }
                }
            }
        }

        // Sort by date/time
        results.sort((a, b) -> a.startTime().compareTo(b.startTime()));
        return results.stream().limit(maxResults).toList();
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public Appointment createAppointment(UUID garageId, Appointment appointment) {
        if (appointment.getStartTime().isBefore(WorkshopClock.now())) {
            throw new IllegalArgumentException("Impossible de créer un rendez-vous dans le passé.");
        }

        // Validate using the same capacity check as isSlotAvailable
        if (!isSlotAvailable(garageId, appointment.getStartTime(), appointment.getEndTime())) {
            throw new SlotNotAvailableException("Ce créneau n'est plus disponible.");
        }

        // Une réservation en ligne est à confirmer, sauf si l'atelier confirme d'office.
        if (appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            appointment.setStatus(AppointmentStatus.PENDING);
        }
        Appointment saved = appointmentRepository.save(appointment);
        log.info("[RDV] Créé id={} garage={}", saved.getId(), garageId);
        return saved;
    }

    /**
     * Crée le rendez-vous d'une réservation dont le code vient d'être vérifié. Le même code envoyé deux
     * fois (double clic, réponse perdue en route) retrouve le rendez-vous au lieu d'échouer.
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public OnlineBooking createFromReservation(UUID garageId, String sessionToken, Appointment appointment) {
        SlotReservation reservation = slotReservationRepository.findBySessionToken(sessionToken)
                .orElseThrow(() -> new SlotNotAvailableException("Ce créneau n'est plus disponible."));
        if (reservation.getAppointmentId() != null) {
            return new OnlineBooking(appointmentRepository.findWithDetails(reservation.getAppointmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", reservation.getAppointmentId())),
                    false);
        }
        if (!isStillFreeFor(reservation)) {
            throw new SlotNotAvailableException("Ce créneau vient d'être pris. Choisissez-en un autre.");
        }
        Appointment saved = appointmentRepository.save(appointment);
        reservation.setConfirmed(true);
        reservation.setAppointmentId(saved.getId());
        log.info("[RDV] Réservé en ligne id={} garage={}", saved.getId(), garageId);
        return new OnlineBooking(saved, true);
    }

    @Transactional
    public Appointment confirmAppointment(UUID id, UUID garageId) {
        Appointment appointment = appointmentRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
        if (appointment.getStatus() != AppointmentStatus.PENDING) {
            throw new IllegalStateException(
                    "Impossible de confirmer un rendez-vous avec le statut : " + appointment.getStatus());
        }
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        log.info("[RDV] Confirmé id={}", id);
        return appointmentRepository.save(appointment);
    }

    @Transactional
    public Appointment startAppointment(UUID id, UUID garageId) {
        Appointment appointment = appointmentRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
        if (appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new IllegalStateException(
                    "Impossible de démarrer un rendez-vous avec le statut : " + appointment.getStatus());
        }
        appointment.setStatus(AppointmentStatus.IN_PROGRESS);
        log.info("[RDV] Démarré id={}", id);
        return appointmentRepository.save(appointment);
    }

    @Transactional
    public Appointment completeAppointment(UUID id, UUID garageId) {
        Appointment appointment = appointmentRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
        if (appointment.getStatus() != AppointmentStatus.IN_PROGRESS) {
            throw new IllegalStateException(
                    "Impossible de terminer un rendez-vous avec le statut : " + appointment.getStatus());
        }
        appointment.setStatus(AppointmentStatus.COMPLETED);
        log.info("[RDV] Terminé id={}", id);
        return appointmentRepository.save(appointment);
    }

    @Transactional
    public Appointment cancelAppointment(UUID id, UUID garageId) {
        Appointment appointment = appointmentRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
        if (appointment.getStatus() == AppointmentStatus.COMPLETED
                || appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new IllegalStateException(
                    "Impossible d'annuler un rendez-vous avec le statut : " + appointment.getStatus());
        }
        appointment.setStatus(AppointmentStatus.CANCELLED);
        log.info("[RDV] Annulé id={}", id);
        return appointmentRepository.save(appointment);
    }

    /**
     * Marque un rendez-vous comme « non présenté ».
     *
     * <p>Réservé aux créneaux déjà passés : avant l'heure du rendez-vous, le client peut encore
     * arriver. Un rendez-vous déjà honoré ou annulé ne peut pas devenir un lapin.
     */
    @Transactional
    public Appointment markNoShow(UUID id, UUID garageId) {
        Appointment appointment = appointmentRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
        if (appointment.getStatus() != AppointmentStatus.PENDING
                && appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new BadRequestException(
                    "Seul un rendez-vous en attente ou confirmé peut être marqué « non présenté » (statut actuel : "
                    + appointment.getStatus() + ").");
        }
        if (appointment.getStartTime() != null && appointment.getStartTime().isAfter(WorkshopClock.now())) {
            throw new BadRequestException("Ce rendez-vous n'a pas encore commencé.");
        }
        appointment.setStatus(AppointmentStatus.NO_SHOW);
        log.info("[RDV] Non présenté id={}", id);
        return appointmentRepository.save(appointment);
    }

    /** Rendez-vous terminé qui n'a rien à facturer : il sort de « À traiter ». */
    @Transactional
    public Appointment setBillingWaived(UUID id, UUID garageId, boolean waived) {
        Appointment appointment = getAppointmentById(id, garageId);
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new BadRequestException("Seul un rendez-vous terminé peut être marqué « rien à facturer ».");
        }
        appointment.setBillingWaivedAt(waived ? LocalDateTime.now() : null);
        return appointmentRepository.save(appointment);
    }

    public Appointment getAppointmentById(UUID id, UUID garageId) {
        return appointmentRepository.findByIdAndGarageId(id, garageId)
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
    public Appointment updateAppointment(UUID garageId, UUID id, Appointment updates) {
        Appointment appointment = appointmentRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));

        if (updates.getStartTime() != null) {
            if (updates.getStartTime().isBefore(WorkshopClock.now())) {
                throw new IllegalArgumentException("Impossible de déplacer un rendez-vous dans le passé.");
            }
            appointment.setStartTime(updates.getStartTime());
        }
        if (updates.getEndTime() != null) {
            appointment.setEndTime(updates.getEndTime());
        }
        if (updates.getClientNotes() != null) {
            appointment.setClientNotes(updates.getClientNotes());
        }
        if (updates.getVehicle() != null) {
            appointment.setVehicle(updates.getVehicle());
        }
        if (updates.getService() != null) {
            appointment.setService(updates.getService());
        }
        if (updates.getMechanic() != null) {
            appointment.setMechanic(updates.getMechanic());
        }

        // Determine max concurrent capacity for the updated time window
        LocalDate date = appointment.getStartTime().toLocalDate();
        DayOfWeekFlag dayFlag = mapDayOfWeek(date.getDayOfWeek());
        List<Availability> availabilities = availabilityRepository
                .findByGarageIdAndDayOfWeekAndActiveTrue(garageId, dayFlag);
        int maxConcurrent = 1;
        for (Availability availability : availabilities) {
            LocalDateTime windowStart = LocalDateTime.of(date, availability.getStartTime());
            LocalDateTime windowEnd = LocalDateTime.of(date, availability.getEndTime());
            if (!appointment.getStartTime().isBefore(windowStart)
                    && !appointment.getEndTime().isAfter(windowEnd)) {
                maxConcurrent = availability.getMaxConcurrentAppointments();
                break;
            }
        }

        long overlapping = appointmentRepository.countOverlappingExcludingAppointment(
                garageId, appointment.getStartTime(), appointment.getEndTime(), appointment.getId());
        if (overlapping >= maxConcurrent) {
            throw new SlotNotAvailableException("Ce créneau n'est plus disponible.");
        }

        Appointment saved = appointmentRepository.save(appointment);
        log.info("[RDV] Mis à jour id={} garage={}", id, garageId);
        return saved;
    }

    @Transactional
    public void deleteAppointment(UUID id, UUID garageId) {
        Appointment appointment = appointmentRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", id));
        appointmentRepository.delete(appointment);
        log.info("[RDV] Supprimé id={}", id);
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
