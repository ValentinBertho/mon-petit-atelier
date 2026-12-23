package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.FacadeRequest;
import com.monpetitatelier.dto.request.PublicPageRequest;
import com.monpetitatelier.entity.Facade;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.enums.GarageType;
import com.monpetitatelier.event.GarageAddressChangedEvent;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.GarageServiceRepository;
import com.monpetitatelier.util.AuditAction;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GarageManagementService {

    private final GarageRepository garageRepository;
    private final GarageServiceRepository garageServiceRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditLogService auditLogService;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHA_NUMERIC = "abcdefghijklmnopqrstuvwxyz0123456789";

    @Transactional
    public Garage createGarage(Garage garage) {
        String slug = generateSlug(garage.getName());
        garage.setSlug(slug);
        if (garage.getDefaultTvaRate() == null) {
            garage.setDefaultTvaRate(new java.math.BigDecimal("20.00"));
        }
        if (garage.getAllowedTvaRates() == null || garage.getAllowedTvaRates().isBlank()) {
            garage.setAllowedTvaRates("20.00,10.00,5.50,0.00");
        }
        Garage saved = garageRepository.save(garage);
        eventPublisher.publishEvent(new GarageAddressChangedEvent(saved.getId()));
        return saved;
    }

    public Garage getGarageById(UUID id) {
        return garageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", id));
    }

    public Garage getGarageBySlug(String slug) {
        return garageRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "slug", slug));
    }

    /** Ateliers dont la page publique peut paraître dans les moteurs de recherche. */
    public List<Garage> getIndexableGarages() {
        return garageRepository.findIndexable(DatabaseResetService.TEST_GARAGE_SLUGS, "");
    }

    public boolean isIndexable(Garage garage) {
        return !garageRepository.findIndexable(DatabaseResetService.TEST_GARAGE_SLUGS, garage.getSlug()).isEmpty();
    }

    @Transactional
    public Garage updateGarage(UUID id, Garage updates) {
        Garage garage = getGarageById(id);
        String previousAddress = addressKey(garage);

        if (updates.getName() != null) {
            garage.setName(updates.getName());
        }
        if (updates.getSiret() != null) {
            // Le SIRET est unique : deux ateliers qui le laissent vide ne doivent pas se gêner.
            garage.setSiret(updates.getSiret().isBlank() ? null : updates.getSiret().strip());
        }
        if (updates.getAddressLine1() != null) {
            garage.setAddressLine1(updates.getAddressLine1());
        }
        if (updates.getAddressLine2() != null) {
            garage.setAddressLine2(updates.getAddressLine2());
        }
        if (updates.getZipCode() != null) {
            garage.setZipCode(updates.getZipCode());
        }
        if (updates.getCity() != null) {
            garage.setCity(updates.getCity());
        }
        if (updates.getPhone() != null) {
            garage.setPhone(updates.getPhone());
        }
        if (updates.getEmail() != null) {
            garage.setEmail(updates.getEmail());
        }
        if (updates.getDescription() != null) {
            garage.setDescription(updates.getDescription());
        }
        if (updates.getLogoUrl() != null) {
            garage.setLogoUrl(updates.getLogoUrl());
        }
        if (updates.getCoverPhotoUrl() != null) {
            garage.setCoverPhotoUrl(updates.getCoverPhotoUrl().isBlank() ? null : updates.getCoverPhotoUrl());
        }
        if (updates.getSubscriptionPlan() != null) {
            garage.setSubscriptionPlan(updates.getSubscriptionPlan());
        }
        if (updates.getDefaultTvaRate() != null) {
            garage.setDefaultTvaRate(updates.getDefaultTvaRate());
        }
        if (updates.getAllowedTvaRates() != null) {
            garage.setAllowedTvaRates(updates.getAllowedTvaRates());
        }
        if (updates.getTvaIntracommunautaire() != null) {
            garage.setTvaIntracommunautaire(updates.getTvaIntracommunautaire());
        }
        if (updates.getVatExempt() != null) {
            garage.setVatExempt(updates.getVatExempt());
        }
        if (updates.getVatOnDebits() != null) {
            garage.setVatOnDebits(updates.getVatOnDebits());
        }
        if (updates.getMediatorName() != null) {
            garage.setMediatorName(updates.getMediatorName());
        }
        if (updates.getMediatorUrl() != null) {
            garage.setMediatorUrl(updates.getMediatorUrl());
        }
        if (updates.getRcs() != null) {
            garage.setRcs(updates.getRcs());
        }
        if (updates.getRcsCity() != null) {
            garage.setRcsCity(updates.getRcsCity());
        }
        if (updates.getCapitalSocial() != null) {
            garage.setCapitalSocial(updates.getCapitalSocial());
        }
        if (updates.getIban() != null) {
            garage.setIban(updates.getIban());
        }
        if (updates.getBic() != null) {
            garage.setBic(updates.getBic());
        }
        if (updates.getCertifications() != null) {
            garage.setCertifications(updates.getCertifications());
        }
        if (updates.getLegalForm() != null) {
            garage.setLegalForm(updates.getLegalForm());
        }

        boolean addressChanged = !Objects.equals(previousAddress, addressKey(garage));
        if (addressChanged) {
            // L'ancienne position ne correspond plus : elle est effacée plutôt que gardée fausse.
            garage.setLatitude(null);
            garage.setLongitude(null);
            garage.setGeocodedAt(null);
        }
        Garage saved = garageRepository.save(garage);
        if (addressChanged) {
            eventPublisher.publishEvent(new GarageAddressChangedEvent(saved.getId()));
        }
        return saved;
    }

    /** Accord du gérant pour apparaître dans l'annuaire des ateliers, daté et journalisé. */
    @Transactional
    public Garage setDirectoryListed(UUID garageId, boolean listed) {
        Garage garage = getGarageById(garageId);
        if (garage.isDirectoryListed() == listed) {
            return garage;
        }
        garage.setDirectoryListed(listed);
        garage.setDirectoryListedAt(listed ? LocalDateTime.now() : null);
        Garage saved = garageRepository.save(garage);
        auditLogService.logCurrentUser(garageId,
                listed ? AuditAction.GARAGE_DIRECTORY_LISTED : AuditAction.GARAGE_DIRECTORY_UNLISTED,
                "GARAGE", garageId.toString(),
                listed ? "Atelier visible dans l'annuaire" : "Atelier retiré de l'annuaire");
        return saved;
    }

    /** Écran « Ma page » : la façade ou la photo, le logo, la présentation et les certifications. */
    @Transactional
    public Garage updatePublicPage(UUID garageId, PublicPageRequest request) {
        Garage garage = getGarageById(garageId);
        FacadeRequest facade = request.getFacade();
        garage.setFacade(facade == null ? null : Facade.builder()
                .building(facade.getBuilding())
                .sign(facade.getSign())
                .bays(facade.getBays())
                .accent(facade.getAccent())
                .wall(facade.getWall())
                .door(facade.getDoor())
                .signText(blankToNull(facade.getSignText()))
                .build());
        garage.setCoverPhotoUrl(blankToNull(request.getCoverPhotoUrl()));
        garage.setLogoUrl(blankToNull(request.getLogoUrl()));
        garage.setDescription(blankToNull(request.getDescription()));
        garage.setCertifications(blankToNull(request.getCertifications()));
        return garageRepository.save(garage);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /**
     * Type d'activité choisi par le gérant (assistant de démarrage, Paramètres). Un atelier créé
     * depuis une demande d'inscription démarre en garage auto : c'est ici qu'un atelier vélo le devient.
     * Absent du builder de {@code updateGarage}, qui pose AUTO par défaut et l'écraserait.
     */
    public Garage setGarageType(UUID garageId, String value) {
        GarageType type;
        try {
            type = GarageType.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Type d'atelier inconnu : " + value);
        }
        Garage garage = getGarageById(garageId);
        if (garage.getGarageType() == type) {
            return garage;
        }
        garage.setGarageType(type);
        return garageRepository.save(garage);
    }

    private static String addressKey(Garage garage) {
        return garage.getAddressLine1() + "|" + garage.getZipCode() + "|" + garage.getCity();
    }

    /** Lignes de la liste de prix qui se réservent (agenda, réservation en ligne). */
    public List<GarageService> getGarageServices(UUID garageId) {
        return garageServiceRepository.findByGarageIdAndActiveTrueAndBookableTrueOrderByNameAsc(garageId);
    }

    @Transactional
    public GarageService addService(UUID garageId, GarageService service) {
        Garage garage = getGarageById(garageId);
        service.setGarage(garage);
        service.priceFromTtc(service.getEstimatedPrice(), defaultRate(garage));
        return garageServiceRepository.save(service);
    }

    @Transactional
    public GarageService updateService(UUID garageId, UUID serviceId, GarageService updates) {
        GarageService service = garageServiceRepository.findByIdAndGarageId(serviceId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("GarageService", "id", serviceId));

        if (updates.getName() != null) {
            service.setName(updates.getName());
        }
        if (updates.getDescription() != null) {
            service.setDescription(updates.getDescription());
        }
        if (updates.getDurationMinutes() != null) {
            service.setDurationMinutes(updates.getDurationMinutes());
        }
        if (updates.getEstimatedPrice() != null) {
            service.priceFromTtc(updates.getEstimatedPrice(), service.getTvaRate());
        }
        // Facultative : une valeur absente retire la catégorie (le formulaire envoie toujours le champ).
        service.setCategory(updates.getCategory());

        return garageServiceRepository.save(service);
    }

    @Transactional
    public void deleteService(UUID garageId, UUID serviceId) {
        GarageService service = garageServiceRepository.findByIdAndGarageId(serviceId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("GarageService", "id", serviceId));
        garageServiceRepository.delete(service);
    }

    /** Taux des prix de l'atelier : 0 en franchise de TVA. */
    public static BigDecimal defaultRate(Garage garage) {
        if (Boolean.TRUE.equals(garage.getVatExempt())) return BigDecimal.ZERO;
        return garage.getDefaultTvaRate() != null ? garage.getDefaultTvaRate() : new BigDecimal("20");
    }

    /** Prestation réservable de cet atelier : une pièce ou une ligne retirée répond 404. */
    public GarageService getBookableService(UUID serviceId, UUID garageId) {
        return garageServiceRepository.findByIdAndGarageId(serviceId, garageId)
                .filter(s -> s.isActive() && s.isBookable() && s.getDurationMinutes() != null)
                .orElseThrow(() -> new ResourceNotFoundException("GarageService", "id", serviceId));
    }

    /** Prestation de cet atelier uniquement : un identifiant d'un autre atelier répond 404. */
    public GarageService getServiceById(UUID serviceId, UUID garageId) {
        return garageServiceRepository.findByIdAndGarageId(serviceId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("GarageService", "id", serviceId));
    }

    @Transactional
    public Garage markOnboardingComplete(UUID garageId) {
        Garage garage = getGarageById(garageId);
        if (!garage.isOnboardingCompleted()) {
            auditLogService.logCurrentUser(garageId, "GARAGE:ONBOARDING_COMPLETED", "Garage", garageId.toString(), null);
        }
        garage.setOnboardingCompleted(true);
        return garageRepository.save(garage);
    }

    private String generateSlug(String name) {
        String baseSlug = name.toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");

        StringBuilder suffix = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            suffix.append(ALPHA_NUMERIC.charAt(RANDOM.nextInt(ALPHA_NUMERIC.length())));
        }

        return baseSlug + "-" + suffix;
    }
}
