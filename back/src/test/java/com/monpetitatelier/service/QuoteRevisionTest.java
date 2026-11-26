package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.QuoteRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Réviser un devis envoyé : un nouveau brouillon le remplace, l'ancien ne peut plus être accepté. */
class QuoteRevisionTest {

    private final QuoteRepository quoteRepository = mock(QuoteRepository.class);
    private final GarageRepository garageRepository = mock(GarageRepository.class);
    private final QuoteService service =
            new QuoteService(quoteRepository, garageRepository, mock(AuditLogService.class),
                    mock(RepairOrderService.class));

    private final UUID garageId = UUID.randomUUID();
    private Quote original;

    @BeforeEach
    void setUp() {
        Garage garage = new Garage();
        garage.setId(garageId);
        when(garageRepository.findById(garageId)).thenReturn(Optional.of(garage));

        original = Quote.builder().quoteNumber("DEV-20261101-0001").status(QuoteStatus.SENT)
                .garage(garage).lines(new ArrayList<>()).build();
        original.setId(UUID.randomUUID());
        original.getLines().add(QuoteLine.builder().quote(original).description("Disques avant").quantity(java.math.BigDecimal.valueOf(2))
                .unitPriceHt(new BigDecimal("50.00")).tvaRate(new BigDecimal("20.00"))
                .totalHt(new BigDecimal("100.00")).totalTtc(new BigDecimal("120.00")).lineType("PART").build());
        when(quoteRepository.findByIdAndGarageId(original.getId(), garageId)).thenReturn(Optional.of(original));
        when(quoteRepository.findFirstByRevisionOfId(original.getId())).thenReturn(Optional.empty());
        when(quoteRepository.save(any(Quote.class))).thenAnswer(inv -> {
            Quote q = inv.getArgument(0);
            if (q.getId() == null) q.setId(UUID.randomUUID());
            return q;
        });

        EntityManager em = mock(EntityManager.class);
        Query sequence = mock(Query.class);
        when(em.createNativeQuery(anyString())).thenReturn(sequence);
        when(sequence.setParameter(anyInt(), any())).thenReturn(sequence);
        when(sequence.getSingleResult()).thenReturn(2);
        ReflectionTestUtils.setField(service, "entityManager", em);
    }

    @Test
    @DisplayName("La révision est un brouillon aux mêmes lignes, relié à l'ancien devis, qui est annulé")
    void revisingCreatesALinkedDraftAndCancelsTheOriginal() {
        Quote revision = service.reviseQuote(original.getId(), garageId);

        assertThat(revision.getStatus()).isEqualTo(QuoteStatus.DRAFT);
        assertThat(revision.getRevisionOf()).isSameAs(original);
        assertThat(revision.getQuoteNumber()).isNotEqualTo(original.getQuoteNumber());
        assertThat(revision.getLines()).singleElement()
                .satisfies(l -> assertThat(l.getDescription()).isEqualTo("Disques avant"));
        assertThat(revision.getTotalTtc()).isEqualByComparingTo("120.00");
        assertThat(original.getStatus()).isEqualTo(QuoteStatus.CANCELLED);
    }

    @ParameterizedTest
    @EnumSource(value = QuoteStatus.class, names = {"DRAFT", "ACCEPTED", "CANCELLED"})
    @DisplayName("Un brouillon, un devis accepté ou annulé ne se révise pas")
    void onlyAQuoteWaitingOrClosedWithoutAgreementCanBeRevised(QuoteStatus status) {
        original.setStatus(status);

        assertThatThrownBy(() -> service.reviseQuote(original.getId(), garageId))
                .isInstanceOf(BadRequestException.class);
        assertThat(original.getStatus()).isEqualTo(status);
    }

    @Test
    @DisplayName("Un devis déjà révisé ne l'est pas une seconde fois")
    void aQuoteIsRevisedOnlyOnce() {
        original.setStatus(QuoteStatus.EXPIRED);
        when(quoteRepository.findFirstByRevisionOfId(original.getId())).thenReturn(Optional.of(new Quote()));

        assertThatThrownBy(() -> service.reviseQuote(original.getId(), garageId))
                .isInstanceOf(BadRequestException.class);
    }
}
