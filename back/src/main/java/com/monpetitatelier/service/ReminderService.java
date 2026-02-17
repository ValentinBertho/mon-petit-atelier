package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.Notification;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.NotificationType;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReminderService {

    private final AppointmentRepository appointmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final VehicleRepository vehicleRepository;
    private final NotificationService notificationService;
    private final EmailService emailService;

    public record ReminderItem(String type, String channel, String title, String recipient, String recipientEmail, String scheduledFor, String message) {}

    public List<ReminderItem> preview(UUID garageId) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime in24h = now.plusHours(24);
        LocalDateTime in48h = now.plusHours(48);

        List<ReminderItem> items = new ArrayList<>();

        List<Appointment> appointments = appointmentRepository.findByGarageIdAndStatusInAndStartTimeBetween(
                garageId,
                List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED),
                now,
                in48h
        );

        for (Appointment appointment : appointments) {
            if (appointment.getClient() == null) continue;
            String clientName = appointment.getClient().getFirstName() + " " + appointment.getClient().getLastName();
            if (!appointment.getStartTime().isAfter(in24h)) {
                items.add(new ReminderItem("APPOINTMENT_REMINDER_24H", "EMAIL", "Rappel RDV 24h", clientName, appointment.getClient().getEmail(),
                        appointment.getStartTime().toString(), "Rappel automatique 24h avant intervention"));
            }
            items.add(new ReminderItem("APPOINTMENT_REMINDER_48H", "EMAIL", "Rappel RDV 48h", clientName, appointment.getClient().getEmail(),
                    appointment.getStartTime().toString(), "Rappel automatique 48h avant intervention"));
        }

        List<Invoice> overdueInvoices = invoiceRepository.findByGarageIdAndStatusInAndDueDateBefore(
                garageId, List.of(InvoiceStatus.ISSUED, InvoiceStatus.OVERDUE), LocalDate.now());
        for (Invoice invoice : overdueInvoices) {
            if (invoice.getClient() == null) continue;
            String clientName = invoice.getClient().getFirstName() + " " + invoice.getClient().getLastName();
            items.add(new ReminderItem("INVOICE_OVERDUE", "EMAIL", "Relance facture impayée", clientName, invoice.getClient().getEmail(),
                    LocalDateTime.now().toString(), "Facture " + invoice.getInvoiceNumber() + " en retard"));
        }

        LocalDate reminderDate = LocalDate.now().plusDays(30);
        List<Vehicle> vehicles = vehicleRepository.findByGarageId(garageId);
        for (Vehicle vehicle : vehicles) {
            if (vehicle.getClient() == null) continue;
            String clientName = vehicle.getClient().getFirstName() + " " + vehicle.getClient().getLastName();
            if (vehicle.getNextMotDate() != null && !vehicle.getNextMotDate().isAfter(reminderDate)) {
                items.add(new ReminderItem("MOT_REMINDER", "EMAIL", "Rappel contrôle technique", clientName, vehicle.getClient().getEmail(),
                        vehicle.getNextMotDate().toString(), "CT proche pour " + vehicle.getRegistrationNumber()));
            }
            if (vehicle.getNextServiceDate() != null && !vehicle.getNextServiceDate().isAfter(reminderDate)) {
                items.add(new ReminderItem("SERVICE_REMINDER", "EMAIL", "Rappel révision annuelle", clientName, vehicle.getClient().getEmail(),
                        vehicle.getNextServiceDate().toString(), "Révision proche pour " + vehicle.getRegistrationNumber()));
            }
        }

        items.sort(Comparator.comparing(ReminderItem::scheduledFor));
        return items;
    }

    @Transactional
    public int dispatch(UUID garageId) {
        List<ReminderItem> items = preview(garageId);
        for (ReminderItem item : items) {
            notificationService.createNotification(Notification.builder()
                    .type(resolveType(item.type()))
                    .title(item.title())
                    .message(item.message())
                    .sentByEmail(true)
                    .sentBySms(false)
                    .build());
            // MVP: email channel only (SMS provider can be plugged later)
            emailService.sendEmail(item.recipientEmail(), item.title(), "<p>" + item.message() + "</p>");
        }
        return items.size();
    }

    private NotificationType resolveType(String type) {
        return switch (type) {
            case "MOT_REMINDER" -> NotificationType.MOT_REMINDER;
            case "SERVICE_REMINDER" -> NotificationType.MAINTENANCE_REMINDER;
            default -> NotificationType.APPOINTMENT_REMINDER;
        };
    }
}
