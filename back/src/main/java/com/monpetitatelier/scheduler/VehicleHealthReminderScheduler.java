package com.monpetitatelier.scheduler;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.dto.response.VehicleHealthResponse.Finding;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.InspectionReport;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.InspectionReportRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.service.AutomationSettingsService;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.ReminderDedupService;
import com.monpetitatelier.service.VehicleHealthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Relance du client sur les points d'inspection restés à suivre (carnet de santé).
 *
 * <p>Une seule relance par inspection, envoyée {@value #DELAY_DAYS} jours après elle, et seulement
 * si rien n'a bougé depuis : aucun OR ouvert après l'inspection sur ce véhicule, aucun RDV à
 * venir. Les inspections plus anciennes que {@value #WINDOW_DAYS} jours ne sont jamais relancées,
 * pour qu'activer la fonction ne déclenche pas une vague d'e-mails sur tout l'historique.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class VehicleHealthReminderScheduler {

    static final int DELAY_DAYS = 60;
    static final int WINDOW_DAYS = 120;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Set<AppointmentStatus> UPCOMING = Set.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED);

    private final InspectionReportRepository inspectionReportRepository;
    private final RepairOrderRepository repairOrderRepository;
    private final AppointmentRepository appointmentRepository;
    private final AutomationSettingsService automationSettingsService;
    private final EmailService emailService;
    private final ReminderDedupService reminderDedupService;
    private final AppProperties appProperties;

    @Scheduled(cron = "0 45 10 * * *")
    @SchedulerLock(name = "sendVehicleHealthReminders", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    @Transactional(readOnly = true)
    public void sendVehicleHealthReminders() {
        sendVehicleHealthReminders(LocalDate.now());
    }

    int sendVehicleHealthReminders(LocalDate today) {
        List<InspectionReport> reports = inspectionReportRepository.findCreatedBetween(
                today.minusDays(WINDOW_DAYS).atStartOfDay(),
                today.minusDays(DELAY_DAYS - 1).atStartOfDay());
        int sent = 0;
        for (InspectionReport report : reports) {
            try {
                if (remind(report, today)) sent++;
            } catch (Exception e) {
                log.error("Relance carnet de santé en échec pour l'inspection {}", report.getId(), e);
            }
        }
        log.info("Relances carnet de santé : {} envoyée(s) sur {} inspection(s) de la fenêtre", sent, reports.size());
        return sent;
    }

    private boolean remind(InspectionReport report, LocalDate today) {
        RepairOrder ro = report.getRepairOrder();
        Vehicle vehicle = ro.getVehicle();
        Garage garage = ro.getGarage();
        Client client = vehicle != null ? vehicle.getClient() : null;
        if (vehicle == null || garage == null || client == null || vehicle.isArchived()) return false;
        // La voiture a changé de propriétaire : l'inspection ne concerne plus celui-ci.
        if (ro.getClient() != null && !ro.getClient().getId().equals(client.getId())) return false;
        if (!automationSettingsService.getOrCreateForGarage(garage.getId()).isHealthReminderEnabled()) return false;
        if (!emailService.canEmailClient(client)) return false;

        List<InspectionReport> history = inspectionReportRepository.findForVehicleHealth(vehicle.getId(), garage.getId());
        // Une inspection plus récente a pris le relais : c'est elle qui sera relancée.
        if (!history.isEmpty() && !history.get(history.size() - 1).getId().equals(report.getId())) return false;

        List<Finding> open = VehicleHealthService.openFindings(history);
        if (open.isEmpty()) return false;
        if (cameBackSince(vehicle.getId(), garage.getId(), ro.getId(), report.getCreatedAt())) return false;

        if (!reminderDedupService.tryReserve("HEALTH_" + report.getId(), "VEHICLE", vehicle.getId())) return false;

        String label = vehicle.getDisplayLabel();
        emailService.sendVehicleHealthReminderEmail(
                garage.getId(),
                client.getEmail(),
                client.getFirstName() != null ? client.getFirstName() : "Client",
                garage.getName(),
                label != null ? label : (vehicle.isCycle() ? "votre vélo" : "votre véhicule"),
                open.stream().map(VehicleHealthReminderScheduler::describe).toList(),
                appProperties.getUrl() + "/garage/" + garage.getSlug(),
                emailService.buildUnsubscribeLink(client, appProperties.getUrl()),
                vehicle.isCycle());
        return true;
    }

    /** Le client est-il revenu, ou a-t-il déjà un RDV ? Une relance serait alors malvenue. */
    private boolean cameBackSince(UUID vehicleId, UUID garageId, UUID inspectedOrderId, LocalDateTime inspectedAt) {
        boolean newerOrder = repairOrderRepository.findByVehicleIdAndGarageIdOrderByCreatedAtDesc(vehicleId, garageId)
                .stream()
                .anyMatch(o -> !o.getId().equals(inspectedOrderId) && o.getCreatedAt().isAfter(inspectedAt));
        if (newerOrder) return true;
        LocalDateTime now = LocalDateTime.now();
        return appointmentRepository.findByGarageIdAndVehicleIdOrderByStartTimeDesc(garageId, vehicleId)
                .stream()
                .anyMatch(a -> UPCOMING.contains(a.getStatus()) && a.getStartTime().isAfter(now));
    }

    static String describe(Finding finding) {
        String level = "RED".equals(finding.status()) ? "attention requise" : "à surveiller";
        StringBuilder text = new StringBuilder(finding.label()).append(" — ").append(level)
                .append(", relevé le ").append(finding.since().format(DATE_FMT));
        if (finding.notes() != null && !finding.notes().isBlank()) {
            text.append(" (").append(finding.notes().strip()).append(")");
        }
        return text.toString();
    }
}
