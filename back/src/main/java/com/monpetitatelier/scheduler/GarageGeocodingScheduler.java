package com.monpetitatelier.scheduler;

import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.service.GarageLocationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Rattrapage des ateliers sans position : ceux qui existaient avant la localisation des adresses,
 * et ceux dont la localisation a échoué (service injoignable). Une adresse jugée introuvable est
 * retentée une fois par jour, au cas où la Base Adresse Nationale l'aurait ajoutée.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class GarageGeocodingScheduler {

    static final int BATCH_SIZE = 20;
    static final int RETRY_AFTER_HOURS = 24;

    private final GarageRepository garageRepository;
    private final GarageLocationService garageLocationService;

    @Scheduled(cron = "0 23 * * * *")
    @SchedulerLock(name = "locateGarages", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void locateGarages() {
        List<UUID> pending = garageRepository.findIdsToGeocode(
                LocalDateTime.now().minusHours(RETRY_AFTER_HOURS), PageRequest.of(0, BATCH_SIZE));
        if (pending.isEmpty()) {
            return;
        }
        int located = 0;
        for (UUID garageId : pending) {
            if (garageLocationService.locate(garageId)) {
                located++;
            }
        }
        log.info("Géocodage des ateliers : {} localisé(s) sur {}", located, pending.size());
    }
}
