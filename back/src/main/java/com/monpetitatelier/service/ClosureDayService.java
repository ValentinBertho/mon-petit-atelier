package com.monpetitatelier.service;

import com.monpetitatelier.entity.ClosureDay;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.ClosureDayRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.util.PublicHoliday;
import com.monpetitatelier.util.WorkshopClock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ClosureDayService {

    private final ClosureDayRepository closureDayRepository;
    private final GarageRepository garageRepository;

    /** Jour de fermeture à annoncer. {@code holiday} est vide pour une fermeture saisie par l'atelier. */
    public record Closure(LocalDate date, PublicHoliday holiday) {}

    public record HolidayChoice(PublicHoliday holiday, LocalDate nextDate, boolean open) {}

    /** Fermé ce jour-là : fermeture saisie par l'atelier, ou jour férié où il n'a pas choisi d'ouvrir. */
    public boolean isClosed(UUID garageId, LocalDate date) {
        if (closureDayRepository.existsByGarageIdAndClosureDate(garageId, date)) {
            return true;
        }
        // L'atelier n'est relu que les jours fériés : une recherche de créneaux parcourt soixante dates.
        return Arrays.stream(PublicHoliday.values()).anyMatch(holiday -> holiday.dateIn(date.getYear()).equals(date))
                && garageRepository.findById(garageId).map(garage -> closedHoliday(garage, date) != null).orElse(false);
    }

    /** Fermetures de la période, bornes comprises, une par jour. */
    public List<Closure> closuresBetween(Garage garage, LocalDate from, LocalDate to) {
        TreeMap<LocalDate, Closure> closures = new TreeMap<>();
        getClosureDays(garage.getId(), from, to)
                .forEach(day -> closures.put(day.getClosureDate(), new Closure(day.getClosureDate(), null)));
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            PublicHoliday holiday = closedHoliday(garage, date);
            if (holiday != null) closures.put(date, new Closure(date, holiday));
        }
        return List.copyOf(closures.values());
    }

    /** Jours fériés de l'atelier, le prochain en premier. */
    @Transactional(readOnly = true)
    public List<HolidayChoice> getHolidays(UUID garageId) {
        return holidayChoices(getGarage(garageId));
    }

    @Transactional
    public List<HolidayChoice> setHolidayOpen(UUID garageId, PublicHoliday holiday, boolean open) {
        Garage garage = getGarage(garageId);
        Set<PublicHoliday> worked = workedHolidays(garage);
        if (open) worked.add(holiday);
        else worked.remove(holiday);
        garage.setWorkedHolidays(worked.isEmpty() ? null
                : worked.stream().map(Enum::name).collect(Collectors.joining(",")));
        return holidayChoices(garageRepository.save(garage));
    }

    private static List<HolidayChoice> holidayChoices(Garage garage) {
        LocalDate today = WorkshopClock.now().toLocalDate();
        Set<PublicHoliday> worked = workedHolidays(garage);
        return PublicHoliday.observedIn(garage.getZipCode()).stream()
                .map(holiday -> new HolidayChoice(holiday, holiday.nextFrom(today), worked.contains(holiday)))
                .sorted(Comparator.comparing(HolidayChoice::nextDate))
                .toList();
    }

    /** Jour férié qui ferme l'atelier à cette date, ou null. */
    private static PublicHoliday closedHoliday(Garage garage, LocalDate date) {
        Set<PublicHoliday> worked = workedHolidays(garage);
        return PublicHoliday.on(date, garage.getZipCode()).stream()
                .filter(holiday -> !worked.contains(holiday)).findFirst().orElse(null);
    }

    private static Set<PublicHoliday> workedHolidays(Garage garage) {
        Set<PublicHoliday> worked = EnumSet.noneOf(PublicHoliday.class);
        if (garage.getWorkedHolidays() != null) {
            List<String> keys = List.of(garage.getWorkedHolidays().split(","));
            Arrays.stream(PublicHoliday.values()).filter(holiday -> keys.contains(holiday.name())).forEach(worked::add);
        }
        return worked;
    }

    private Garage getGarage(UUID garageId) {
        return garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
    }

    @Transactional
    public ClosureDay createClosureDay(UUID garageId, ClosureDay closureDay) {
        closureDay.setGarage(getGarage(garageId));
        return closureDayRepository.save(closureDay);
    }

    public ClosureDay getClosureDayById(UUID id, UUID garageId) {
        return closureDayRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("ClosureDay", "id", id));
    }

    public List<ClosureDay> getClosureDaysByGarage(UUID garageId) {
        return closureDayRepository.findByGarageId(garageId);
    }

    public List<ClosureDay> getClosureDays(UUID garageId, LocalDate startDate, LocalDate endDate) {
        return closureDayRepository.findByGarageIdAndClosureDateBetween(garageId, startDate, endDate);
    }

    @Transactional
    public ClosureDay updateClosureDay(UUID id, UUID garageId, ClosureDay updates) {
        ClosureDay closureDay = closureDayRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("ClosureDay", "id", id));

        if (updates.getClosureDate() != null) {
            closureDay.setClosureDate(updates.getClosureDate());
        }
        if (updates.getReason() != null) {
            closureDay.setReason(updates.getReason());
        }

        return closureDayRepository.save(closureDay);
    }

    @Transactional
    public void deleteClosureDay(UUID id, UUID garageId) {
        ClosureDay closureDay = closureDayRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("ClosureDay", "id", id));
        closureDayRepository.delete(closureDay);
    }
}
