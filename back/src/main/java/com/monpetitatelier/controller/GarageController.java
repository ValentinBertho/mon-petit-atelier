package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.GarageRequest;
import com.monpetitatelier.dto.request.GarageServiceRequest;
import com.monpetitatelier.dto.request.InspectionTemplateRequest;
import com.monpetitatelier.dto.request.PublicPageRequest;
import com.monpetitatelier.dto.response.EmailQueueResponse;
import com.monpetitatelier.dto.response.FacadeResponse;
import com.monpetitatelier.dto.response.GarageResponse;
import com.monpetitatelier.dto.response.GarageServiceResponse;
import com.monpetitatelier.dto.response.InspectionTemplateResponse;
import com.monpetitatelier.dto.response.SearchResponse;
import com.monpetitatelier.entity.EmailQueue;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.repository.EmailQueueRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.service.GarageManagementService;
import com.monpetitatelier.service.GarageModuleService;
import com.monpetitatelier.service.InspectionTemplateService;
import com.monpetitatelier.service.PdfGeneratorService;
import com.monpetitatelier.service.SearchService;
import com.monpetitatelier.service.FecExportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages")
@RequiredArgsConstructor
public class GarageController {

    private final GarageManagementService garageManagementService;
    private final GarageModuleService garageModuleService;
    private final InspectionTemplateService inspectionTemplateService;
    private final SearchService searchService;
    private final FecExportService fecExportService;
    private final EmailQueueRepository emailQueueRepository;
    private final GarageRepository garageRepository;
    private final PdfGeneratorService pdfGeneratorService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<GarageResponse> createGarage(@Valid @RequestBody GarageRequest request) {
        Garage garage = Garage.builder()
                .name(request.getName())
                .siret(request.getSiret())
                .addressLine1(request.getAddressLine1())
                .addressLine2(request.getAddressLine2())
                .zipCode(request.getZipCode())
                .city(request.getCity())
                .phone(request.getPhone())
                .email(request.getEmail())
                .description(request.getDescription())
                .logoUrl(request.getLogoUrl())
                .coverPhotoUrl(request.getCoverPhotoUrl())
                .subscriptionPlan(request.getSubscriptionPlan())
                .defaultTvaRate(request.getDefaultTvaRate())
                .tvaIntracommunautaire(request.getTvaIntracommunautaire())
                .vatExempt(request.getVatExempt() != null ? request.getVatExempt() : false)
                .vatOnDebits(request.getVatOnDebits() != null ? request.getVatOnDebits() : false)
                .mediatorName(request.getMediatorName())
                .mediatorUrl(request.getMediatorUrl())
                .rcs(request.getRcs())
                .rcsCity(request.getRcsCity())
                .capitalSocial(request.getCapitalSocial())
                .legalForm(request.getLegalForm())
                .build();

        garage.setAllowedTvaRatesList(request.getAllowedTvaRates());

        Garage saved = garageManagementService.createGarage(garage);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToGarageResponse(saved));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@garageAccessValidator.hasAccess(authentication, #id)")
    public ResponseEntity<GarageResponse> getGarage(@PathVariable UUID id) {
        Garage garage = garageManagementService.getGarageById(id);
        return ResponseEntity.ok(mapToGarageResponse(garage));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('GARAGE_OWNER','ADMIN') and @garageAccessValidator.hasAccess(authentication, #id)")
    public ResponseEntity<GarageResponse> updateGarage(@PathVariable UUID id,
                                                       @Valid @RequestBody GarageRequest request) {
        Garage garage = Garage.builder()
                .name(request.getName())
                .siret(request.getSiret())
                .addressLine1(request.getAddressLine1())
                .addressLine2(request.getAddressLine2())
                .zipCode(request.getZipCode())
                .city(request.getCity())
                .phone(request.getPhone())
                .email(request.getEmail())
                .description(request.getDescription())
                .logoUrl(request.getLogoUrl())
                .coverPhotoUrl(request.getCoverPhotoUrl())
                .subscriptionPlan(request.getSubscriptionPlan())
                .defaultTvaRate(request.getDefaultTvaRate())
                .tvaIntracommunautaire(request.getTvaIntracommunautaire())
                .vatExempt(request.getVatExempt())
                .vatOnDebits(request.getVatOnDebits())
                .mediatorName(request.getMediatorName())
                .mediatorUrl(request.getMediatorUrl())
                .rcs(request.getRcs())
                .rcsCity(request.getRcsCity())
                .capitalSocial(request.getCapitalSocial())
                .iban(request.getIban())
                .bic(request.getBic())
                .certifications(request.getCertifications())
                .legalForm(request.getLegalForm())
                .build();

        garage.setAllowedTvaRatesList(request.getAllowedTvaRates());

        Garage updated = garageManagementService.updateGarage(id, garage);
        if (request.getDirectoryListed() != null) {
            updated = garageManagementService.setDirectoryListed(id, request.getDirectoryListed());
        }
        if (request.getGarageType() != null && !request.getGarageType().isBlank()) {
            updated = garageManagementService.setGarageType(id, request.getGarageType());
        }
        return ResponseEntity.ok(mapToGarageResponse(updated));
    }

    @PutMapping("/{id}/public-page")
    @PreAuthorize("hasAnyRole('GARAGE_OWNER','ADMIN') and @garageAccessValidator.hasAccess(authentication, #id)")
    public ResponseEntity<GarageResponse> updatePublicPage(@PathVariable UUID id,
                                                           @Valid @RequestBody PublicPageRequest request) {
        return ResponseEntity.ok(mapToGarageResponse(garageManagementService.updatePublicPage(id, request)));
    }

    @GetMapping("/{garageId}/services")
    @PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
    public ResponseEntity<List<GarageServiceResponse>> getGarageServices(@PathVariable UUID garageId) {
        List<GarageService> services = garageManagementService.getGarageServices(garageId);
        List<GarageServiceResponse> responses = services.stream()
                .map(this::mapToServiceResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @PostMapping("/{garageId}/services")
    @PreAuthorize("hasAnyRole('GARAGE_OWNER','ADMIN') and @garageAccessValidator.hasAccess(authentication, #garageId)")
    public ResponseEntity<GarageServiceResponse> addService(@PathVariable UUID garageId,
                                                            @Valid @RequestBody GarageServiceRequest request) {
        GarageService service = GarageService.builder()
                .name(request.getName())
                .description(request.getDescription())
                .durationMinutes(request.getDurationMinutes())
                .estimatedPrice(request.getEstimatedPrice())
                .category(request.getCategory())
                .active(true)
                .build();

        GarageService saved = garageManagementService.addService(garageId, service);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToServiceResponse(saved));
    }

    @PutMapping("/{garageId}/services/{serviceId}")
    @PreAuthorize("hasAnyRole('GARAGE_OWNER','ADMIN') and @garageAccessValidator.hasAccess(authentication, #garageId)")
    public ResponseEntity<GarageServiceResponse> updateService(@PathVariable UUID garageId,
                                                               @PathVariable UUID serviceId,
                                                               @Valid @RequestBody GarageServiceRequest request) {
        GarageService service = GarageService.builder()
                .name(request.getName())
                .description(request.getDescription())
                .durationMinutes(request.getDurationMinutes())
                .estimatedPrice(request.getEstimatedPrice())
                .category(request.getCategory())
                .build();

        GarageService updated = garageManagementService.updateService(garageId, serviceId, service);
        return ResponseEntity.ok(mapToServiceResponse(updated));
    }

    @DeleteMapping("/{garageId}/services/{serviceId}")
    @PreAuthorize("hasAnyRole('GARAGE_OWNER','ADMIN') and @garageAccessValidator.hasAccess(authentication, #garageId)")
    public ResponseEntity<Void> deleteService(@PathVariable UUID garageId,
                                              @PathVariable UUID serviceId) {
        garageManagementService.deleteService(garageId, serviceId);
        return ResponseEntity.noContent().build();
    }

    private GarageResponse mapToGarageResponse(Garage garage) {
        return GarageResponse.builder()
                .id(garage.getId())
                .name(garage.getName())
                .siret(garage.getSiret())
                .addressLine1(garage.getAddressLine1())
                .addressLine2(garage.getAddressLine2())
                .zipCode(garage.getZipCode())
                .city(garage.getCity())
                .phone(garage.getPhone())
                .email(garage.getEmail())
                .description(garage.getDescription())
                .slug(garage.getSlug())
                .logoUrl(garage.getLogoUrl())
                .coverPhotoUrl(garage.getCoverPhotoUrl())
                .facade(FacadeResponse.of(garage.getFacade()))
                .active(garage.isActive())
                .subscriptionPlan(garage.getSubscriptionPlan())
                .defaultTvaRate(garage.getDefaultTvaRate())
                .allowedTvaRates(garage.getAllowedTvaRatesList())
                .tvaIntracommunautaire(garage.getTvaIntracommunautaire())
                .vatExempt(garage.getVatExempt())
                .vatOnDebits(garage.getVatOnDebits())
                .mediatorName(garage.getMediatorName())
                .mediatorUrl(garage.getMediatorUrl())
                .rcs(garage.getRcs())
                .rcsCity(garage.getRcsCity())
                .capitalSocial(garage.getCapitalSocial())
                .iban(garage.getIban())
                .bic(garage.getBic())
                .certifications(garage.getCertifications())
                .legalForm(garage.getLegalForm())
                .onboardingCompleted(garage.isOnboardingCompleted())
                .garageType(garage.getGarageType() != null ? garage.getGarageType().name() : null)
                .directoryListed(garage.isDirectoryListed())
                .directoryListedAt(garage.getDirectoryListedAt())
                .located(garage.getLatitude() != null && garage.getLongitude() != null)
                .geocodedAt(garage.getGeocodedAt())
                .createdAt(garage.getCreatedAt())
                .activeModules(garageModuleService.getEnabledModules(garage.getId()).stream()
                        .map(Enum::name).toList())
                .build();
    }

    @PostMapping("/{id}/complete-onboarding")
    @PreAuthorize("hasAnyRole('GARAGE_OWNER','ADMIN') and @garageAccessValidator.hasAccess(authentication, #id)")
    public ResponseEntity<GarageResponse> completeOnboarding(@PathVariable UUID id) {
        Garage updated = garageManagementService.markOnboardingComplete(id);
        return ResponseEntity.ok(mapToGarageResponse(updated));
    }

    // ── Inspection template ───────────────────────────────────────────────────

    @GetMapping("/{garageId}/inspection-template")
    @PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
    public ResponseEntity<InspectionTemplateResponse> getInspectionTemplate(@PathVariable UUID garageId) {
        return ResponseEntity.ok(inspectionTemplateService.getTemplate(garageId));
    }

    @PutMapping("/{garageId}/inspection-template")
    @PreAuthorize("hasAnyRole('GARAGE_OWNER','ADMIN') and @garageAccessValidator.hasAccess(authentication, #garageId)")
    public ResponseEntity<InspectionTemplateResponse> saveInspectionTemplate(
            @PathVariable UUID garageId,
            @RequestBody @Valid InspectionTemplateRequest request) {
        return ResponseEntity.ok(inspectionTemplateService.saveTemplate(garageId, request));
    }

    // ── Notification log ─────────────────────────────────────────────────────

    @GetMapping("/{garageId}/notification-log")
    @PreAuthorize("hasRole('GARAGE_OWNER') and @garageAccessValidator.hasAccess(authentication, #garageId)")
    public ResponseEntity<List<EmailQueueResponse>> getNotificationLog(@PathVariable UUID garageId) {
        List<EmailQueue> entries = emailQueueRepository.findTop50ByGarageIdOrderByCreatedAtDesc(garageId);
        List<EmailQueueResponse> response = entries.stream()
                .map(e -> EmailQueueResponse.builder()
                        .id(e.getId())
                        .recipient(e.getRecipient())
                        .subject(e.getSubject())
                        .status(e.getStatus())
                        .attempts(e.getAttempts())
                        .errorMessage(e.getErrorMessage())
                        .sentAt(e.getSentAt())
                        .createdAt(e.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }

    // ── RGPD register ────────────────────────────────────────────────────────

    @GetMapping("/{garageId}/search")
    @PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
    public ResponseEntity<SearchResponse> search(@PathVariable UUID garageId,
                                                  @RequestParam(name = "q", defaultValue = "") String query,
                                                  org.springframework.security.core.Authentication authentication) {
        boolean includeInvoices = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_GARAGE_OWNER".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
        return ResponseEntity.ok(searchService.search(garageId, query, includeInvoices));
    }

    @GetMapping("/{garageId}/exports/fec")
    @PreAuthorize("hasRole('GARAGE_OWNER') and @garageAccessValidator.hasAccess(authentication, #garageId)")
    public ResponseEntity<byte[]> exportFec(@PathVariable UUID garageId,
                                             @RequestParam String startDate,
                                             @RequestParam String endDate) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new RuntimeException("Garage not found"));
        java.time.LocalDate start = java.time.LocalDate.parse(startDate);
        java.time.LocalDate end = java.time.LocalDate.parse(endDate);
        String fec = fecExportService.generateFec(garageId, start, end);

        String siren = garage.getSiret() != null && garage.getSiret().length() >= 9
                ? garage.getSiret().substring(0, 9) : "000000000";
        String filename = "FEC_" + siren + "_" + end.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd")) + ".txt";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/plain;charset=UTF-8"));
        headers.setContentDispositionFormData("attachment", filename);
        return ResponseEntity.ok().headers(headers).body(fec.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @GetMapping(value = "/{garageId}/rgpd-register", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasRole('GARAGE_OWNER') and @garageAccessValidator.hasAccess(authentication, #garageId)")
    public ResponseEntity<byte[]> downloadRgpdRegister(@PathVariable UUID garageId) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new RuntimeException("Garage not found"));
        byte[] pdf = pdfGeneratorService.generateRgpdRegisterPdf(garage);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "registre-rgpd.pdf");
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private GarageServiceResponse mapToServiceResponse(GarageService service) {
        return GarageServiceResponse.builder()
                .id(service.getId())
                .name(service.getName())
                .description(service.getDescription())
                .durationMinutes(service.getDurationMinutes())
                .estimatedPrice(service.getEstimatedPrice())
                .active(service.isActive())
                .category(service.getCategory())
                .build();
    }
}
