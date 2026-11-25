package com.monpetitatelier.service;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoiceLine;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.InvoiceType;
import com.monpetitatelier.entity.enums.OperationCategory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathFactory;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FacturXServiceTest {

    private final FacturXService service = new FacturXService();

    @Test
    void issuedInvoiceCarriesSellerBuyerLinesAndTotalsOfThePdf() throws Exception {
        Invoice invoice = invoice(garage(false, "FR32123456789"), proClient());
        invoice.getLines().add(line("Vidange", 1, "80.00", "20.00"));
        invoice.getLines().add(line("Filtre à huile", 2, "12.50", "20.00"));
        invoice.getLines().add(line("Contrôle antipollution", 1, "30.00", "10.00"));

        Document xml = parse(service.buildXml(invoice).orElseThrow());

        assertThat(text(xml, "//*[local-name()='ExchangedDocument']/*[local-name()='ID']")).isEqualTo("FAC-20261110-0001");
        assertThat(text(xml, "//*[local-name()='ExchangedDocument']/*[local-name()='TypeCode']")).isEqualTo("380");
        assertThat(text(xml, "//*[local-name()='GuidelineSpecifiedDocumentContextParameter']/*[local-name()='ID']"))
                .isEqualTo("urn:cen.eu:en16931:2017");
        assertThat(text(xml, "//*[local-name()='SellerTradeParty']/*[local-name()='SpecifiedLegalOrganization']/*[local-name()='ID']"))
                .isEqualTo("123456789");
        assertThat(text(xml, "//*[local-name()='SellerTradeParty']//*[local-name()='SpecifiedTaxRegistration']/*[local-name()='ID']"))
                .isEqualTo("FR32123456789");
        assertThat(text(xml, "//*[local-name()='BuyerTradeParty']/*[local-name()='Name']")).isEqualTo("Transports Monfort");
        assertThat(text(xml, "//*[local-name()='BuyerTradeParty']/*[local-name()='SpecifiedLegalOrganization']/*[local-name()='ID']"))
                .isEqualTo("987654321");
        assertThat(count(xml, "//*[local-name()='IncludedSupplyChainTradeLineItem']")).isEqualTo(3);

        // 80 + 25 + 30 HT ; TVA 16 + 5 + 3 ; TTC 159.
        assertThat(text(xml, "//*[local-name()='SpecifiedTradeSettlementHeaderMonetarySummation']/*[local-name()='LineTotalAmount']")).isEqualTo("135.00");
        assertThat(text(xml, "//*[local-name()='SpecifiedTradeSettlementHeaderMonetarySummation']/*[local-name()='TaxTotalAmount']")).isEqualTo("24.00");
        assertThat(text(xml, "//*[local-name()='SpecifiedTradeSettlementHeaderMonetarySummation']/*[local-name()='GrandTotalAmount']")).isEqualTo("159.00");
        assertThat(count(xml, "//*[local-name()='ApplicableHeaderTradeSettlement']/*[local-name()='ApplicableTradeTax']")).isEqualTo(2);
        assertThat(text(xml, "//*[local-name()='IBANID']")).isEqualTo("FR7630006000011234567890189");
    }

    @Test
    void creditNoteIsType381WithPositiveAmountsAndRefersToTheInvoice() throws Exception {
        Invoice original = invoice(garage(false, "FR32123456789"), proClient());
        Invoice credit = invoice(original.getGarage(), original.getClient());
        credit.setType(InvoiceType.CREDIT_NOTE);
        credit.setInvoiceNumber("AV-20261110-0001");
        credit.setCreditNoteForInvoice(original);
        credit.getLines().add(line("Vidange", -1, "-80.00", "20.00"));

        Document xml = parse(service.buildXml(credit).orElseThrow());

        assertThat(text(xml, "//*[local-name()='ExchangedDocument']/*[local-name()='TypeCode']")).isEqualTo("381");
        assertThat(text(xml, "//*[local-name()='GrandTotalAmount']")).isEqualTo("96.00");
        assertThat(text(xml, "//*[local-name()='BilledQuantity']")).isEqualTo("1");
        assertThat(text(xml, "//*[local-name()='InvoiceReferencedDocument']/*[local-name()='IssuerAssignedID']"))
                .isEqualTo("FAC-20261110-0001");
    }

    @Test
    void franchiseInvoiceIsExemptWithTheArticle293BReason() throws Exception {
        Invoice invoice = invoice(garage(true, null), privateClient());
        invoice.getLines().add(line("Réglage dérailleur", 1, "25.00", "0.00"));

        Document xml = parse(service.buildXml(invoice).orElseThrow());

        String tax = "//*[local-name()='ApplicableHeaderTradeSettlement']/*[local-name()='ApplicableTradeTax']";
        assertThat(text(xml, tax + "/*[local-name()='CategoryCode']")).isEqualTo("E");
        assertThat(text(xml, tax + "/*[local-name()='ExemptionReasonCode']")).isEqualTo("VATEX-FR-FRANCHISE");
        assertThat(text(xml, tax + "/*[local-name()='CalculatedAmount']")).isEqualTo("0.00");
        assertThat(text(xml, "//*[local-name()='SellerTradeParty']/*[local-name()='SpecifiedTaxRegistration']/*[local-name()='ID']/@schemeID"))
                .isEqualTo("FC");
        assertThat(text(xml, "//*[local-name()='BuyerTradeParty']/*[local-name()='Name']")).isEqualTo("Julie Morel");
    }

    @Test
    void vatOnDebitsIsDeclaredOnTheVatBreakdown() throws Exception {
        Garage garage = garage(false, "FR32123456789");
        garage.setVatOnDebits(true);
        Invoice invoice = invoice(garage, privateClient());
        invoice.getLines().add(line("Vidange", 1, "80.00", "20.00"));

        Document xml = parse(service.buildXml(invoice).orElseThrow());

        assertThat(text(xml, "//*[local-name()='ApplicableHeaderTradeSettlement']/*[local-name()='ApplicableTradeTax']/*[local-name()='DueDateTypeCode']"))
                .isEqualTo("5");
    }

    @Test
    void noXmlForADraftNorForAGarageChargingVatWithoutVatNumber() {
        Invoice draft = invoice(garage(false, "FR32123456789"), privateClient());
        draft.setStatus(InvoiceStatus.DRAFT);
        assertThat(service.buildXml(draft)).isEmpty();

        Invoice noVatNumber = invoice(garage(false, null), privateClient());
        assertThat(service.buildXml(noVatNumber)).isEmpty();
    }

    @Test
    void userTextIsEscaped() throws Exception {
        Invoice invoice = invoice(garage(false, "FR32123456789"), privateClient());
        invoice.getLines().add(line("Pneus <Michelin> & montage", 1, "100.00", "20.00"));

        Document xml = parse(service.buildXml(invoice).orElseThrow());

        assertThat(text(xml, "//*[local-name()='SpecifiedTradeProduct']/*[local-name()='Name']"))
                .isEqualTo("Pneus <Michelin> & montage");
    }

    static Garage garage(boolean vatExempt, String vatNumber) {
        return Garage.builder()
                .name("Garage Martin & Fils")
                .siret("12345678900012")
                .addressLine1("12 rue des Lilas")
                .zipCode("56000")
                .city("Vannes")
                .email("contact@garage-martin.fr")
                .vatExempt(vatExempt)
                .tvaIntracommunautaire(vatNumber)
                .iban("FR76 3000 6000 0112 3456 7890 189")
                .bic("AGRIFRPP")
                .build();
    }

    static Client proClient() {
        return Client.builder()
                .firstName("Claire").lastName("Monfort")
                .companyName("Transports Monfort").siren("987654321").vatNumber("FR12987654321")
                .addressLine1("3 avenue du Port").zipCode("56100").city("Lorient")
                .email("fleet@monfort-logistique.fr")
                .build();
    }

    static Client privateClient() {
        return Client.builder().firstName("Julie").lastName("Morel")
                .addressLine1("8 impasse du Moulin").zipCode("56000").city("Vannes").build();
    }

    static Invoice invoice(Garage garage, Client client) {
        return Invoice.builder()
                .invoiceNumber("FAC-20261110-0001")
                .status(InvoiceStatus.ISSUED)
                .issueDate(LocalDate.of(2026, 11, 10))
                .dueDate(LocalDate.of(2026, 12, 10))
                .operationCategory(OperationCategory.MIXED)
                .garage(garage)
                .client(client)
                .lines(new ArrayList<>(List.of()))
                .build();
    }

    static InvoiceLine line(String description, int quantity, String unitPriceHt, String rate) {
        BigDecimal ht = new BigDecimal(unitPriceHt).multiply(BigDecimal.valueOf(Math.abs(quantity)));
        BigDecimal ttc = ht.add(ht.multiply(new BigDecimal(rate)).divide(new BigDecimal("100")))
                .setScale(2, java.math.RoundingMode.HALF_UP);
        return InvoiceLine.builder()
                .description(description).quantity(BigDecimal.valueOf(quantity))
                .unitPriceHt(new BigDecimal(unitPriceHt)).tvaRate(new BigDecimal(rate))
                .totalHt(ht).totalTtc(ttc)
                .build();
    }

    private static Document parse(byte[] xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
    }

    private static String text(Document doc, String xpath) throws Exception {
        XPath xp = XPathFactory.newInstance().newXPath();
        return xp.evaluate(xpath, doc).trim();
    }

    private static int count(Document doc, String xpath) throws Exception {
        XPath xp = XPathFactory.newInstance().newXPath();
        return ((Double) xp.evaluate("count(" + xpath + ")", doc, javax.xml.xpath.XPathConstants.NUMBER)).intValue();
    }
}
