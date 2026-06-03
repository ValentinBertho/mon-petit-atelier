package com.monpetitatelier.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ScheduledTasksService {

    private final SlotReservationService slotReservationService;

    /**
     * Clean up expired slot reservations every 5 minutes.
     */
    @Scheduled(fixedDelay = 5 * 60 * 1000)
    @SchedulerLock(name = "cleanExpiredSlotReservations", lockAtMostFor = "PT5M", lockAtLeastFor = "PT5S")
    public void cleanExpiredSlotReservations() {
        slotReservationService.cleanExpiredReservations();
    }
}
