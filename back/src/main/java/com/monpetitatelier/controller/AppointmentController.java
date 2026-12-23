package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.AppointmentRequest;
import com.monpetitatelier.dto.response.AppointmentResponse;
import com.monpetitatelier.dto.response.BookingMatchResponse;
import com.monpetitatelier.dto.response.TimeSlotResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.dto.request.AppointmentMessageRequest;
import com.monpetitatelier.dto.response.AppointmentMessageResponse;
import com.monpetitatelier.entity.AppointmentMessage;
import com.monpetitatelier.entity.enums.MessageSender;
import com.monpetitatelier.repository.AppointmentMessageRepository;
import com.monpetitatelier.security.UserPrincipal;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.security.GarageAccessValidator;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.security.RequiresModule;
import com.monpetitatelier.service.AppointmentMessageService;
import com.monpetitatelier.service.AppointmentService;
import com.monpetitatelier.service.BookingMatchService;
import com.monpetitatelier.service.ClientService;
import com.monpetitatelier.service.GarageManagementService;
import com.monpetitatelier.service.NotificationTriggerService;
import com.monpetitatelier.service.VehicleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/appointments")
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
@RequiresModule(GarageModule.BOOKING)
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final com.monpetitatelier.service.BookingRetryService bookingRetryService;
    private final AppointmentMessageService messageService;
    private final AppointmentMessageRepository appointmentMessageRepository;
    private final ClientService clientService;
    private final GarageManagementService garageManagementService;
    private final VehicleService vehicleService;
    private final RepairOrderRepository repairOrderRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final QuoteRepository quoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final NotificationTriggerService notificationTriggerService;
    private final BookingMatchService bookingMatchService;

    @GetMapping
    public ResponseEntity<?> listAppointments(
            @PathVariable UUID garageId,
            @RequestParam(required = false) LocalDate date,
            @RequestParam(required = false) UUID clientId,
            @RequestParam(required = false, defaultValue = "false") boolean paginated,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {

        // Fiche client : tous ses RDV dans cet atelier, passés compris, du plus récent au plus ancien
        if (clientId != null) {
            return ResponseEntity.ok(appointmentRepository
                    .findByGarageIdAndClientIdOrderByStartTimeDesc(garageId, clientId).stream()
                    .map(this::mapToResponse)
                    .toList());
        }

        // When a specific date is requested, return the full list (bounded by day)
        if (date != null) {
            List<AppointmentResponse> responses = appointmentService
                    .getAppointmentsByGarage(garageId, date).stream()
                    .map(this::mapToResponse)
                    .toList();
            return ResponseEntity.ok(responses);
        }

        // Paginated mode (used by management views with large datasets)
        if (paginated) {
            int cappedSize = Math.min(size, 200);
            PageRequest pageRequest = PageRequest.of(page, cappedSize,
                    Sort.by("startTime").ascending());
            Page<AppointmentResponse> result = appointmentRepository
                    .findByGarageIdAndStartTimeGreaterThanEqualOrderByStartTimeAsc(
                            garageId, LocalDate.now().atStartOfDay(), pageRequest)
                    .map(this::mapToResponse);
            return ResponseEntity.ok(result);
        }

        // Default: return upcoming appointments (non-paginated, same as before)
        List<AppointmentResponse> responses = appointmentRepository
                .findByGarageIdAndStartTimeGreaterThanEqualOrderByStartTimeAsc(
                        garageId, LocalDate.now().atStartOfDay())
                .stream()
                .map(this::mapToResponse)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/week")
    public ResponseEntity<List<AppointmentResponse>> listByWeek(@PathVariable UUID garageId,
                                                                @RequestParam LocalDate weekStart) {
        List<Appointment> appointments = appointmentService.getAppointmentsByGarageAndWeek(garageId, weekStart);
        List<AppointmentResponse> responses = appointments.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<AppointmentResponse> getAppointment(@PathVariable UUID garageId,
                                                               @PathVariable UUID id) {
        Appointment appointment = appointmentService.getAppointmentById(id, garageId);
        return ResponseEntity.ok(mapToResponse(appointment));
    }

    @GetMapping("/slots")
    public ResponseEntity<List<TimeSlotResponse>> getAvailableSlots(@PathVariable UUID garageId,
                                                                    @RequestParam LocalDate date,
                                                                    @RequestParam UUID serviceId) {
        List<AppointmentService.TimeSlot> slots = appointmentService.getAvailableSlots(garageId, date, serviceId);
        List<TimeSlotResponse> responses = slots.stream()
                .map(ts -> TimeSlotResponse.builder()
                        .startTime(ts.startTime())
                        .endTime(ts.endTime())
                        .available(true)
                        .build())
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @PostMapping
    // Suspend the class-level read-only transaction so the insert runs in its OWN fresh
    // SERIALIZABLE transaction (via BookingRetryService) — see BookingRetryService for the rationale.
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public ResponseEntity<AppointmentResponse> createAppointment(@PathVariable UUID garageId,
                                                                 @Valid @RequestBody AppointmentRequest request) {
        GarageService service = garageManagementService.getServiceById(request.getServiceId(), garageId);
        var garage = garageManagementService.getGarageById(garageId);

        var vehicle = request.getVehicleId() != null
                ? vehicleService.getVehicleById(request.getVehicleId(), garageId) : null;
        var client = vehicle != null ? vehicle.getClient()
                : (request.getClientId() != null ? clientService.getClientById(request.getClientId(), garageId) : null);

        var mechanic = request.getMechanicId() != null
                ? resolveMechanicForGarage(request.getMechanicId(), garageId) : null;

        Appointment saved = bookingRetryService.createWithRetry(garageId, () -> Appointment.builder()
                .startTime(request.getStartTime())
                .endTime(request.getStartTime().plusMinutes(service.getDurationMinutes()))
                .status(AppointmentStatus.PENDING)
                .clientNotes(request.getClientNotes())
                .garage(garage)
                .service(service)
                .vehicle(vehicle)
                .client(client)
                .mechanic(mechanic)
                .build());
        // Notify garage staff of new appointment
        try { notificationTriggerService.notifyGarageNewAppointment(saved); }
        catch (Exception e) { log.warn("[RDV] Notification garage (nouveau RDV) en échec: {}", e.getMessage()); }
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }


    @PatchMapping("/{id}")
    @Transactional
    public ResponseEntity<AppointmentResponse> updateAppointment(@PathVariable UUID garageId,
                                                                 @PathVariable UUID id,
                                                                 @RequestBody AppointmentRequest request) {
        Appointment appointment = appointmentService.getAppointmentById(id, garageId);

        if (request.getStartTime() != null) {
            appointment.setStartTime(request.getStartTime());
            int duration = appointment.getService() != null ? appointment.getService().getDurationMinutes() : 60;
            appointment.setEndTime(request.getStartTime().plusMinutes(duration));
        }
        if (request.getClientNotes() != null) {
            appointment.setClientNotes(request.getClientNotes());
        }
        if (request.getVehicleId() != null) {
            appointment.setVehicle(vehicleService.getVehicleById(request.getVehicleId(), garageId));
        }
        if (request.getClientId() != null) {
            appointment.setClient(clientService.getClientById(request.getClientId(), garageId));
        }
        if (request.getServiceId() != null) {
            GarageService service = garageManagementService.getServiceById(request.getServiceId(), garageId);
            appointment.setService(service);
            if (appointment.getStartTime() != null) {
                appointment.setEndTime(appointment.getStartTime().plusMinutes(service.getDurationMinutes()));
            }
        }
        if (request.getMechanicId() != null) {
            appointment.setMechanic(resolveMechanicForGarage(request.getMechanicId(), garageId));
        }

        Appointment saved = appointmentService.updateAppointment(garageId, id, appointment);
        return ResponseEntity.ok(mapToResponse(saved));
    }

    @PatchMapping("/{id}/confirm")
    @Transactional
    public ResponseEntity<AppointmentResponse> confirmAppointment(@PathVariable UUID garageId,
                                                                  @PathVariable UUID id) {
        Appointment appointment = appointmentService.confirmAppointment(id, garageId);
        notificationTriggerService.notifyAppointmentStatusChanged(appointment, com.monpetitatelier.entity.enums.AppointmentStatus.CONFIRMED);
        return ResponseEntity.ok(mapToResponse(appointment));
    }

    @PatchMapping("/{id}/start")
    @Transactional
    public ResponseEntity<AppointmentResponse> startAppointment(@PathVariable UUID garageId,
                                                                @PathVariable UUID id) {
        Appointment appointment = appointmentService.startAppointment(id, garageId);
        return ResponseEntity.ok(mapToResponse(appointment));
    }

    @PatchMapping("/{id}/complete")
    @Transactional
    public ResponseEntity<AppointmentResponse> completeAppointment(@PathVariable UUID garageId,
                                                                   @PathVariable UUID id) {
        Appointment appointment = appointmentService.completeAppointment(id, garageId);
        return ResponseEntity.ok(mapToResponse(appointment));
    }

    @PatchMapping("/{id}/cancel")
    @Transactional
    public ResponseEntity<AppointmentResponse> cancelAppointment(@PathVariable UUID garageId,
                                                                 @PathVariable UUID id) {
        Appointment appointment = appointmentService.cancelAppointment(id, garageId);
        notificationTriggerService.notifyAppointmentStatusChanged(appointment, com.monpetitatelier.entity.enums.AppointmentStatus.CANCELLED);
        return ResponseEntity.ok(mapToResponse(appointment));
    }

    @PatchMapping("/{id}/no-show")
    @Transactional
    public ResponseEntity<AppointmentResponse> markNoShow(@PathVariable UUID garageId,
                                                          @PathVariable UUID id) {
        Appointment appointment = appointmentService.markNoShow(id, garageId);
        return ResponseEntity.ok(mapToResponse(appointment));
    }

    /** « Rien à facturer » sur un rendez-vous terminé, ou retour en arrière. */
    @PatchMapping("/{id}/billing-waived")
    @Transactional
    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    public ResponseEntity<AppointmentResponse> setBillingWaived(@PathVariable UUID garageId,
                                                                @PathVariable UUID id,
                                                                @RequestParam boolean waived) {
        return ResponseEntity.ok(mapToResponse(appointmentService.setBillingWaived(id, garageId, waived)));
    }

    /** Fiche déjà au garage qui ressemble à celle de la personne qui a réservé en ligne. 204 s'il n'y en a pas. */
    @GetMapping("/{id}/client-match")
    public ResponseEntity<BookingMatchResponse> getClientMatch(@PathVariable UUID garageId, @PathVariable UUID id) {
        return bookingMatchService.find(garageId, id).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /** « C'est la même personne » : les deux fiches n'en font plus qu'une. */
    @PostMapping("/{id}/client-match/merge")
    @Transactional
    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    public ResponseEntity<Void> mergeClientMatch(@PathVariable UUID garageId,
                                                 @PathVariable UUID id,
                                                 @RequestParam UUID clientId,
                                                 @AuthenticationPrincipal UserPrincipal principal) {
        bookingMatchService.merge(garageId, id, clientId, principal.getId());
        return ResponseEntity.noContent().build();
    }

    /** « La voiture est à lui maintenant » : elle quitte la fiche {@code clientId}. */
    @PostMapping("/{id}/client-match/transfer-vehicle")
    @Transactional
    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    public ResponseEntity<Void> transferVehicleOfClientMatch(@PathVariable UUID garageId,
                                                             @PathVariable UUID id,
                                                             @RequestParam UUID clientId) {
        bookingMatchService.transferVehicle(garageId, id, clientId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/assign-mechanic")
    @Transactional
    public ResponseEntity<AppointmentResponse> assignMechanic(@PathVariable UUID garageId,
                                                               @PathVariable UUID id,
                                                               @RequestParam UUID mechanicId) {
        Appointment appointment = appointmentService.getAppointmentById(id, garageId);
        appointment.setMechanic(resolveMechanicForGarage(mechanicId, garageId));
        Appointment saved = appointmentRepository.save(appointment);
        return ResponseEntity.ok(mapToResponse(saved));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteAppointment(@PathVariable UUID garageId,
                                                   @PathVariable UUID id) {
        appointmentService.deleteAppointment(id, garageId);
        return ResponseEntity.noContent().build();
    }

    /** Resolve a mechanic by id and verify it belongs to the same garage (prevents cross-tenant assignment). */
    private User resolveMechanicForGarage(UUID mechanicId, UUID garageId) {
        User mechanic = userRepository.findById(mechanicId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", mechanicId));
        if (mechanic.getGarage() == null || !mechanic.getGarage().getId().equals(garageId)) {
            throw new ResourceNotFoundException("User", "id", mechanicId);
        }
        return mechanic;
    }

    // Message endpoints
    @GetMapping("/{appointmentId}/messages")
    public ResponseEntity<List<AppointmentMessageResponse>> getMessages(@PathVariable UUID garageId,
                                                                         @PathVariable UUID appointmentId) {
        // Verify the appointment belongs to this garage before exposing its conversation
        appointmentService.getAppointmentById(appointmentId, garageId);
        List<AppointmentMessageResponse> messages = messageService.getMessages(appointmentId);
        return ResponseEntity.ok(messages);
    }

    @PostMapping("/{appointmentId}/messages")
    @Transactional
    public ResponseEntity<AppointmentMessageResponse> createMessage(@PathVariable UUID garageId,
                                                                     @PathVariable UUID appointmentId,
                                                                     @Valid @RequestBody AppointmentMessageRequest request,
                                                                     Authentication authentication) {
        // Verify the appointment belongs to this garage before posting into its conversation
        appointmentService.getAppointmentById(appointmentId, garageId);
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userPrincipal.getId()));

        AppointmentMessageResponse message = messageService.createMessage(
                appointmentId, request, MessageSender.GARAGE, user);
        // Notify client of new message from garage
        try {
            appointmentMessageRepository.findById(message.getId()).ifPresent(
                    msg -> notificationTriggerService.notifyClientNewMessageFromGarage(msg));
        } catch (Exception e) {
            log.warn("[RDV] Notification client (nouveau message) en échec: {}", e.getMessage());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(message);
    }

    @PostMapping("/{appointmentId}/messages/mark-read")
    @Transactional
    public ResponseEntity<Void> markMessagesAsRead(@PathVariable UUID garageId,
                                                    @PathVariable UUID appointmentId) {
        appointmentService.getAppointmentById(appointmentId, garageId);
        messageService.markAsReadByGarage(appointmentId);
        return ResponseEntity.ok().build();
    }

    private AppointmentResponse mapToResponse(Appointment appointment) {
        // Look up linked repair order
        Optional<RepairOrder> linkedRepairOrder = repairOrderRepository.findForAppointment(appointment.getId());
        Optional<Quote> linkedQuote = quoteRepository.findFirstByAppointmentIdOrderByCreatedAtDesc(appointment.getId());
        Optional<Invoice> linkedInvoice = linkedRepairOrder.flatMap(ro -> invoiceRepository.findForRepairOrder(ro.getId()))
                .or(() -> linkedQuote.flatMap(q -> invoiceRepository.findForQuote(q.getId())))
                .filter(invoice -> invoice.getStatus() != InvoiceStatus.CANCELLED)
                .or(() -> invoiceRepository.findFirstByAppointmentIdAndStatusNotOrderByCreatedAtDesc(
                        appointment.getId(), InvoiceStatus.CANCELLED));

        return AppointmentResponse.builder()
                .id(appointment.getId())
                .startTime(appointment.getStartTime())
                .endTime(appointment.getEndTime())
                .status(appointment.getStatus().name())
                .notes(appointment.getNotes())
                .clientNotes(appointment.getClientNotes())
                .clientFullName(appointment.getClient() != null
                        ? appointment.getClient().getFirstName() + " " + appointment.getClient().getLastName()
                        : null)
                .clientPhone(appointment.getClient() != null
                        ? appointment.getClient().getPhone()
                        : null)
                .vehicleInfo(appointment.getVehicle() != null
                        ? appointment.getVehicle().getDisplayLabel()
                        : null)
                .serviceName(appointment.getService() != null
                        ? appointment.getService().getName()
                        : null)
                .serviceDuration(appointment.getService() != null
                        ? appointment.getService().getDurationMinutes()
                        : null)
                .clientId(appointment.getClient() != null ? appointment.getClient().getId() : null)
                .vehicleId(appointment.getVehicle() != null ? appointment.getVehicle().getId() : null)
                .serviceId(appointment.getService() != null ? appointment.getService().getId() : null)
                .mechanicId(appointment.getMechanic() != null ? appointment.getMechanic().getId() : null)
                .mechanicFullName(appointment.getMechanic() != null
                        ? appointment.getMechanic().getFirstName() + " " + appointment.getMechanic().getLastName()
                        : null)
                .linkedQuoteId(linkedQuote.map(Quote::getId).orElse(null))
                .linkedQuoteNumber(linkedQuote.map(Quote::getQuoteNumber).orElse(null))
                .linkedRepairOrderId(linkedRepairOrder.map(RepairOrder::getId).orElse(null))
                .linkedRepairOrderNumber(linkedRepairOrder.map(RepairOrder::getOrderNumber).orElse(null))
                .linkedRepairOrderStatus(linkedRepairOrder.map(ro -> ro.getStatus().name()).orElse(null))
                .billingWaived(appointment.getBillingWaivedAt() != null)
                .linkedInvoiceId(linkedInvoice.map(Invoice::getId).orElse(null))
                .linkedInvoiceNumber(linkedInvoice.map(Invoice::getInvoiceNumber).orElse(null))
                .createdAt(appointment.getCreatedAt())
                .build();
    }
}
