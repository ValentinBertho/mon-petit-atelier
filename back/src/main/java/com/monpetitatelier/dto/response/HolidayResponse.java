package com.monpetitatelier.dto.response;

import com.monpetitatelier.service.ClosureDayService;

import java.time.LocalDate;

/** Jour férié, sa prochaine date, et si l'atelier ouvre ce jour-là. */
public record HolidayResponse(String key, String label, LocalDate nextDate, boolean open) {

    public static HolidayResponse of(ClosureDayService.HolidayChoice choice) {
        return new HolidayResponse(choice.holiday().name(), choice.holiday().label(), choice.nextDate(), choice.open());
    }
}
