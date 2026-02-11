package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.AppointmentMessageRequest;
import com.monpetitatelier.dto.response.AppointmentMessageResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.AppointmentMessage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.MessageSender;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.AppointmentMessageRepository;
import com.monpetitatelier.repository.AppointmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AppointmentMessageService {

    private final AppointmentMessageRepository messageRepository;
    private final AppointmentRepository appointmentRepository;

    @Transactional(readOnly = true)
    public List<AppointmentMessageResponse> getMessages(UUID appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId.toString())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        return messageRepository.findByAppointmentIdOrderByCreatedAtAsc(appointmentId.toString())
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public AppointmentMessageResponse createMessage(UUID appointmentId, AppointmentMessageRequest request,
                                                     MessageSender sender, User user) {
        Appointment appointment = appointmentRepository.findById(appointmentId.toString())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        AppointmentMessage message = AppointmentMessage.builder()
                .appointment(appointment)
                .message(request.getMessage())
                .sender(sender)
                .user(sender == MessageSender.GARAGE ? user : null)
                .createdAt(LocalDateTime.now())
                .readByClient(sender == MessageSender.CLIENT)
                .readByGarage(sender == MessageSender.GARAGE)
                .build();

        message = messageRepository.save(message);
        return toResponse(message);
    }

    @Transactional
    public void markAsReadByClient(UUID appointmentId) {
        List<AppointmentMessage> messages = messageRepository.findByAppointmentIdOrderByCreatedAtAsc(appointmentId.toString());
        messages.forEach(msg -> {
            if (!msg.getReadByClient()) {
                msg.setReadByClient(true);
            }
        });
        messageRepository.saveAll(messages);
    }

    @Transactional
    public void markAsReadByGarage(UUID appointmentId) {
        List<AppointmentMessage> messages = messageRepository.findByAppointmentIdOrderByCreatedAtAsc(appointmentId.toString());
        messages.forEach(msg -> {
            if (!msg.getReadByGarage()) {
                msg.setReadByGarage(true);
            }
        });
        messageRepository.saveAll(messages);
    }

    private AppointmentMessageResponse toResponse(AppointmentMessage message) {
        String senderName = null;
        if (message.getSender() == MessageSender.GARAGE && message.getUser() != null) {
            senderName = message.getUser().getFirstName() + " " + message.getUser().getLastName();
        } else if (message.getSender() == MessageSender.CLIENT) {
            senderName = message.getAppointment().getClient().getFirstName() + " " +
                         message.getAppointment().getClient().getLastName();
        }

        return AppointmentMessageResponse.builder()
                .id(message.getId())
                .appointmentId(message.getAppointment().getId())
                .message(message.getMessage())
                .sender(message.getSender())
                .senderName(senderName)
                .createdAt(message.getCreatedAt())
                .readByClient(message.getReadByClient())
                .readByGarage(message.getReadByGarage())
                .build();
    }
}
