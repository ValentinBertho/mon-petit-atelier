package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Rappel daté de l'équipe sur un atelier ; échu, il remonte dans les signaux du cockpit. */
@Entity
@Table(name = "admin_garage_reminders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminGarageReminder extends BaseEntity {

    @Column(name = "garage_id", nullable = false)
    private UUID garageId;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "text", nullable = false, length = 300)
    private String text;

    @Column(name = "done_at")
    private LocalDateTime doneAt;

    @Column(name = "created_by", length = 120)
    private String createdBy;
}
