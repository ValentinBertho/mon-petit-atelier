package com.monpetitatelier.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class NearestSlotResponse {
    private LocalDate date;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
}
