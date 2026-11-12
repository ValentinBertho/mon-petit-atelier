package com.monpetitatelier.service;

import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PdfStatusLabelTest {

    @Test
    void everyStatusPrintsAFrenchLabelAndNeverTheEnumName() {
        for (InvoiceStatus s : InvoiceStatus.values()) {
            assertThat(PdfGeneratorService.invoiceStatusLabel(s, false)).isNotBlank().isNotEqualTo(s.name());
            assertThat(PdfGeneratorService.invoiceStatusLabel(s, true)).isNotBlank().isNotEqualTo(s.name());
        }
        for (QuoteStatus s : QuoteStatus.values()) {
            assertThat(PdfGeneratorService.quoteStatusLabel(s)).isNotBlank().isNotEqualTo(s.name());
        }
        for (RepairOrderStatus s : RepairOrderStatus.values()) {
            assertThat(PdfGeneratorService.repairOrderStatusLabel(s)).isNotBlank().isNotEqualTo(s.name());
        }
    }

    @Test
    void creditNoteLabelsAreMasculine() {
        assertThat(PdfGeneratorService.invoiceStatusLabel(InvoiceStatus.ISSUED, false)).isEqualTo("Émise");
        assertThat(PdfGeneratorService.invoiceStatusLabel(InvoiceStatus.ISSUED, true)).isEqualTo("Émis");
        assertThat(PdfGeneratorService.invoiceStatusLabel(InvoiceStatus.PARTIALLY_PAID, false)).isEqualTo("Acompte versé");
    }
}
