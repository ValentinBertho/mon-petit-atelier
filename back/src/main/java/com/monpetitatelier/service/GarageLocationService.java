package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.event.GarageAddressChangedEvent;
import com.monpetitatelier.repository.GarageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Tient à jour la position des ateliers. Appelé en tâche de fond après l'enregistrement d'une
 * adresse, et par {@code GarageGeocodingScheduler} pour les ateliers restés sans position.
 *
 * <p>Un échec n'a aucune conséquence pour le gérant : sa fiche est déjà enregistrée, et l'atelier
 * sera retenté plus tard.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GarageLocationService {

    private final GarageRepository garageRepository;
    private final GeocodingService geocodingService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onAddressChanged(GarageAddressChangedEvent event) {
        locate(event.garageId());
    }

    /**
     * Localise l'adresse actuelle de l'atelier. Pas de transaction ouverte pendant l'appel au
     * service externe : lecture, appel, puis écriture.
     *
     * @return {@code true} si une position a été trouvée
     */
    public boolean locate(UUID garageId) {
        if (!geocodingService.isEnabled()) {
            return false;
        }
        Garage garage = garageRepository.findById(garageId).orElse(null);
        if (garage == null || garage.isDemo()) {
            return false;
        }

        Optional<GeocodingService.Coordinates> found;
        try {
            found = geocodingService.locate(garage.getAddressLine1(), garage.getZipCode(), garage.getCity());
        } catch (GeocodingService.GeocodingUnavailableException e) {
            log.warn("Géocodage de l'atelier {} impossible pour l'instant : {}", garageId, e.getMessage());
            return false;
        }

        // Relue juste avant l'écriture : le gérant a pu modifier sa fiche pendant l'appel.
        Garage current = garageRepository.findById(garageId).orElse(null);
        if (current == null || !sameAddress(garage, current)) {
            return false;
        }
        current.setLatitude(found.map(GeocodingService.Coordinates::latitude).orElse(null));
        current.setLongitude(found.map(GeocodingService.Coordinates::longitude).orElse(null));
        current.setGeocodedAt(LocalDateTime.now());
        garageRepository.save(current);
        if (found.isEmpty()) {
            log.info("Adresse de l'atelier {} introuvable par le géocodage", garageId);
        }
        return found.isPresent();
    }

    private static boolean sameAddress(Garage a, Garage b) {
        return java.util.Objects.equals(a.getAddressLine1(), b.getAddressLine1())
                && java.util.Objects.equals(a.getZipCode(), b.getZipCode())
                && java.util.Objects.equals(a.getCity(), b.getCity());
    }
}
