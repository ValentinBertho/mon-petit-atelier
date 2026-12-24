package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.exception.SlotNotAvailableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Wraps appointment creation with a retry on serialization failures.
 *
 * Why a separate bean: {@link AppointmentService#createAppointment} is
 * {@code @Transactional(SERIALIZABLE)}. It must be invoked through the Spring proxy for the
 * isolation level to actually apply — calling it from another method of the SAME bean (or from a
 * controller that already opened its own transaction) makes Spring JOIN the existing transaction and
 * SILENTLY IGNORE the SERIALIZABLE upgrade, which was the root cause of the double-booking window.
 *
 * This bean is intentionally NOT transactional: each attempt runs the capacity-check + insert in its
 * own fresh SERIALIZABLE transaction. Under concurrency PostgreSQL aborts the loser with a
 * serialization failure (SQLState 40001); we retry a few times, then surface a clean
 * "slot taken" error instead of a raw 500.
 *
 * NB: a PostgreSQL GiST exclusion constraint was considered but is NOT used here, because it can only
 * enforce "no overlap" (capacity 1); it is incompatible with garages configured with
 * maxConcurrentAppointments &gt; 1 (multi-bay). SERIALIZABLE + retry enforces the correct capacity
 * for any value.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BookingRetryService {

    private static final int MAX_ATTEMPTS = 4;

    private final AppointmentService appointmentService;

    public Appointment createWithRetry(UUID garageId, Supplier<Appointment> appointmentSupplier) {
        return withRetry(garageId, () -> appointmentService.createAppointment(garageId, appointmentSupplier.get()));
    }

    /** Rendez-vous d'une réservation en ligne, créé une seule fois par code. */
    public AppointmentService.OnlineBooking createFromReservation(UUID garageId, String sessionToken,
                                                                  Supplier<Appointment> appointmentSupplier) {
        return withRetry(garageId, () -> appointmentService.createFromReservation(garageId, sessionToken,
                appointmentSupplier.get()));
    }

    private <T> T withRetry(UUID garageId, Supplier<T> creation) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return creation.get();
            } catch (ConcurrencyFailureException e) {
                if (attempt >= MAX_ATTEMPTS) {
                    log.warn("[RDV] Conflit de sérialisation persistant après {} tentatives garage={}", attempt, garageId);
                    throw new SlotNotAvailableException("Ce créneau vient d'être pris. Veuillez en choisir un autre.");
                }
                log.debug("[RDV] Conflit de sérialisation (tentative {}/{}), nouvel essai", attempt, MAX_ATTEMPTS);
                try {
                    Thread.sleep(20L * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new SlotNotAvailableException("Réservation interrompue, veuillez réessayer.");
                }
            }
        }
        // Unreachable
        throw new SlotNotAvailableException("Ce créneau vient d'être pris. Veuillez en choisir un autre.");
    }
}
