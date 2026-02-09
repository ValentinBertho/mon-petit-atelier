package com.monpetitatelier.dto.request;

import com.monpetitatelier.entity.enums.DayOfWeekFlag;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalTime;

@Data
public class AvailabilityRequest {

    @NotNull
    private DayOfWeekFlag dayOfWeek;

    @NotNull
    private LocalTime startTime;

    @NotNull
    private LocalTime endTime;

    @NotNull
    private Integer slotDurationMinutes;
}
