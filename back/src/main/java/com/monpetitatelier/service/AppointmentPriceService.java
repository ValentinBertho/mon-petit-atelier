package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.util.MoneyMath;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Prix d'un rendez-vous repris dans le document qui le suit : la prestation réservée arrive au devis
 * et à l'OR avec son prix de la liste de prix. Avant, seul son nom était repris, à 0 €.
 */
@Service
@RequiredArgsConstructor
public class AppointmentPriceService {

    private final QuoteRepository quoteRepository;
    private final RepairOrderService repairOrderService;

    /** Sans effet sans rendez-vous, ou si la prestation n'a pas de prix (« sur devis »). */
    public void addServiceLine(Quote quote, Appointment appointment) {
        QuoteLine line = serviceLine(appointment);
        if (line != null) {
            line.setQuote(quote);
            quote.getLines().add(line);
        }
    }

    /**
     * Crée l'OR du rendez-vous avec ses prix. Un devis signé pour ce rendez-vous l'emporte sur le prix
     * de la prestation : ses lignes sont reprises et il est rattaché à l'OR.
     */
    @Transactional
    public RepairOrder openRepairOrder(UUID garageId, RepairOrder order, Appointment appointment) {
        Quote signed = appointment == null ? null : signedQuote(appointment);
        if (signed != null) {
            signed.getLines().forEach(line -> order.getLines().add(RepairOrderService.toOrderLine(line, order)));
        } else {
            QuoteLine line = serviceLine(appointment);
            if (line != null) order.getLines().add(RepairOrderService.toOrderLine(line, order));
        }
        RepairOrder saved = repairOrderService.createRepairOrder(garageId, order);
        if (signed != null) {
            signed.setRepairOrder(saved);
            quoteRepository.save(signed);
        }
        return saved;
    }

    private Quote signedQuote(Appointment appointment) {
        return quoteRepository.findFirstByAppointmentIdOrderByCreatedAtDesc(appointment.getId())
                .filter(q -> q.getStatus() == QuoteStatus.ACCEPTED && !q.isComplementary() && q.getRepairOrder() == null)
                .orElse(null);
    }

    private static QuoteLine serviceLine(Appointment appointment) {
        GarageService service = appointment == null ? null : appointment.getService();
        if (service == null || service.getEstimatedPrice() == null || service.getEstimatedPrice().signum() <= 0) {
            return null;
        }
        // Atelier passé en franchise après la saisie du prix : le client paie toujours le prix affiché.
        boolean exempt = Boolean.TRUE.equals(service.getGarage().getVatExempt());
        BigDecimal rate = exempt ? BigDecimal.ZERO : service.getTvaRate();
        BigDecimal unitPriceHt = exempt ? service.getEstimatedPrice() : service.getPriceHt();
        return QuoteLine.builder()
                .description(service.getName())
                .quantity(BigDecimal.ONE)
                .unitPriceHt(unitPriceHt)
                .tvaRate(rate)
                .totalHt(MoneyMath.lineHt(unitPriceHt, BigDecimal.ONE))
                .totalTtc(MoneyMath.lineTtc(unitPriceHt, rate))
                .lineType(service.getLineType())
                .build();
    }
}
