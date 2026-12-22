package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.WorkshopCatalogItemRequest;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.enums.ServiceCategory;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.GarageServiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Une ligne, un prix : TTC et HT ne divergent jamais, quel que soit celui qui est saisi. */
class WorkshopCatalogServiceTest {

    private final GarageServiceRepository repository = mock(GarageServiceRepository.class);
    private final AppointmentRepository appointments = mock(AppointmentRepository.class);
    private final GarageManagementService garages = mock(GarageManagementService.class);
    private final WorkshopCatalogService service = new WorkshopCatalogService(repository, appointments, garages);

    private final UUID garageId = UUID.randomUUID();
    private final UUID itemId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(garages.getGarageById(garageId)).thenReturn(new Garage());
    }

    @Test
    void theOtherPriceFollowsTheOneTyped() {
        WorkshopCatalogItemRequest ttc = request();
        ttc.setPriceTtc(new BigDecimal("65"));
        ttc.setDefaultPriceHt(new BigDecimal("999"));
        assertThat(service.create(garageId, ttc).getPriceHt()).isEqualByComparingTo("54.17");

        WorkshopCatalogItemRequest ht = request();
        ht.setDefaultPriceHt(new BigDecimal("28.50"));
        GarageService part = service.create(garageId, ht);
        assertThat(part.getEstimatedPrice()).isEqualByComparingTo("34.20");
        assertThat(part.isBookable()).isFalse();
    }

    @Test
    void anOlderScreenDoesNotTakeAServiceOutOfTheAgenda() {
        GarageService known = GarageService.builder().name("Vidange").durationMinutes(45)
                .category(ServiceCategory.SERVICING).build();
        when(repository.findByIdAndGarageId(itemId, garageId)).thenReturn(Optional.of(known));
        WorkshopCatalogItemRequest request = request();
        request.setDefaultPriceHt(new BigDecimal("60"));

        GarageService updated = service.update(garageId, itemId, request);

        assertThat(updated.isBookable()).isTrue();
        assertThat(updated.getDurationMinutes()).isEqualTo(45);
        assertThat(updated.getCategory()).isEqualTo(ServiceCategory.SERVICING);
        assertThat(updated.getEstimatedPrice()).isEqualByComparingTo("72.00");
    }

    @Test
    void aBookableLineNeedsADurationAndAPartNeedsAPrice() {
        WorkshopCatalogItemRequest bookable = request();
        bookable.setBookable(true);
        assertThatThrownBy(() -> service.create(garageId, bookable))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("durée");
        bookable.setDurationMinutes(30);
        assertThat(service.create(garageId, bookable).getEstimatedPrice()).isNull();

        assertThatThrownBy(() -> service.create(garageId, request()))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("prix");
    }

    @Test
    void aLineUsedByAppointmentsIsNotDeleted() {
        GarageService known = GarageService.builder().name("Vidange").build();
        when(repository.findByIdAndGarageId(itemId, garageId)).thenReturn(Optional.of(known));
        when(appointments.existsByServiceId(itemId)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(garageId, itemId))
                .isInstanceOf(ConflictException.class).hasMessageContaining("Désactivez");
        verify(repository, never()).delete(any());
    }

    private static WorkshopCatalogItemRequest request() {
        WorkshopCatalogItemRequest request = new WorkshopCatalogItemRequest();
        request.setName("Vidange");
        request.setLineType("OTHER");
        request.setTvaRate(new BigDecimal("20"));
        return request;
    }
}
