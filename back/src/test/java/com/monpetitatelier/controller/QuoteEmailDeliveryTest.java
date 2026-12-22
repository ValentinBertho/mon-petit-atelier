package com.monpetitatelier.controller;

import com.monpetitatelier.dto.response.EmailDelivery;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.MagicLinkService;
import com.monpetitatelier.service.PdfGeneratorService;
import com.monpetitatelier.service.QuoteService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** « Envoyer le devis » dit si un e-mail est vraiment parti. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class QuoteEmailDeliveryTest {

    @Mock QuoteService quoteService;
    @Mock PdfGeneratorService pdfGeneratorService;
    @Mock MagicLinkService magicLinkService;
    @Mock EmailService emailService;
    @Mock InvoiceRepository invoiceRepository;
    @InjectMocks QuoteController controller;

    private final UUID garageId = UUID.randomUUID();
    private final UUID quoteId = UUID.randomUUID();

    private EmailDelivery send(String email) {
        Quote quote = Quote.builder().quoteNumber("DEV-1").status(QuoteStatus.SENT)
                .garage(Garage.builder().name("Garage").build())
                .client(Client.builder().firstName("Marie").lastName("Durand").email(email).build()).build();
        quote.setId(quoteId);
        when(quoteService.markAsSent(quoteId, garageId)).thenReturn(quote);
        return controller.sendQuoteByEmail(garageId, quoteId).getBody().getEmailDelivery();
    }

    @Test
    void aClientWithAnAddressReceivesTheQuote() {
        assertThat(send("marie@example.com")).isEqualTo(EmailDelivery.SENT);
    }

    @Test
    void withoutAnAddressNothingIsAnnounced() {
        assertThat(send(null)).isEqualTo(EmailDelivery.NO_ADDRESS);
        assertThat(send(" ")).isEqualTo(EmailDelivery.NO_ADDRESS);
        verifyNoInteractions(emailService);
    }

    @Test
    void aFailedSendIsReported() {
        doThrow(new RuntimeException("refusé")).when(emailService)
                .sendQuoteWithPdfEmail(any(), any(), any(), any(), any(), any(), any(), any(), any());
        assertThat(send("marie@example.com")).isEqualTo(EmailDelivery.FAILED);
    }
}
