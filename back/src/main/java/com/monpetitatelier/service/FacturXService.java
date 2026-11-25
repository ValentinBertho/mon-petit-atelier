package com.monpetitatelier.service;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoiceLine;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.InvoiceType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Builds the Factur-X XML (UN/CEFACT CII, profile EN 16931) embedded in issued invoices.
 *
 * <p>The XML repeats what the PDF shows, amounts included: totals come from the stored lines, not
 * recomputed, so the two can never disagree. A credit note is stored with negative amounts; in
 * the XML it becomes a type 381 document with positive amounts that refers to the invoice it
 * cancels, as EN 16931 requires.
 */
@Service
@Slf4j
public class FacturXService {

    public static final String FILE_NAME = "factur-x.xml";
    public static final String CONFORMANCE_LEVEL = "EN 16931";

    static final String EXEMPTION_FRANCHISE_CODE = "VATEX-FR-FRANCHISE";
    static final String EXEMPTION_FRANCHISE_TEXT = "TVA non applicable, art. 293 B du CGI";

    private static final DateTimeFormatter CII_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    /**
     * The XML to embed, or empty when the invoice cannot carry one: a draft has no number yet,
     * and a garage that charges VAT without a VAT number would produce an XML that fails the
     * EN 16931 rules (BR-S-02). Such an invoice keeps its plain PDF.
     */
    public Optional<byte[]> buildXml(Invoice invoice) {
        if (invoice.getInvoiceNumber() == null || invoice.getStatus() == InvoiceStatus.DRAFT
                || invoice.getIssueDate() == null || invoice.getGarage() == null || invoice.getClient() == null) {
            return Optional.empty();
        }
        Garage garage = invoice.getGarage();
        if (!isVatExempt(garage) && isBlank(garage.getTvaIntracommunautaire())) {
            log.info("[FACTUR-X] Facture {} sans XML : l'atelier facture la TVA sans n° de TVA intracommunautaire",
                    invoice.getInvoiceNumber());
            return Optional.empty();
        }
        return Optional.of(toXml(invoice).getBytes(StandardCharsets.UTF_8));
    }

    String toXml(Invoice invoice) {
        Garage garage = invoice.getGarage();
        Client client = invoice.getClient();
        boolean creditNote = invoice.getType() == InvoiceType.CREDIT_NOTE;
        boolean exempt = isVatExempt(garage);
        List<InvoiceLine> lines = invoice.getLines() != null ? invoice.getLines() : List.of();

        // Per rate: taxable base and VAT, summed from the stored lines like the PDF totals.
        Map<BigDecimal, BigDecimal[]> byRate = new TreeMap<>();
        BigDecimal lineTotal = BigDecimal.ZERO;
        BigDecimal taxTotal = BigDecimal.ZERO;
        for (InvoiceLine line : lines) {
            BigDecimal ht = abs(line.getTotalHt());
            BigDecimal tva = abs(line.getTotalTtc()).subtract(ht);
            BigDecimal rate = exempt ? BigDecimal.ZERO : rate(line);
            BigDecimal[] sums = byRate.computeIfAbsent(rate, r -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            sums[0] = sums[0].add(ht);
            sums[1] = sums[1].add(exempt ? BigDecimal.ZERO : tva);
            lineTotal = lineTotal.add(ht);
            taxTotal = taxTotal.add(exempt ? BigDecimal.ZERO : tva);
        }
        BigDecimal grandTotal = lineTotal.add(taxTotal);

        StringBuilder x = new StringBuilder(4096);
        x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
         .append("<rsm:CrossIndustryInvoice")
         .append(" xmlns:rsm=\"urn:un:unece:uncefact:data:standard:CrossIndustryInvoice:100\"")
         .append(" xmlns:ram=\"urn:un:unece:uncefact:data:standard:ReusableAggregateBusinessInformationEntity:100\"")
         .append(" xmlns:qdt=\"urn:un:unece:uncefact:data:standard:QualifiedDataType:100\"")
         .append(" xmlns:udt=\"urn:un:unece:uncefact:data:standard:UnqualifiedDataType:100\">\n");

        x.append("<rsm:ExchangedDocumentContext><ram:GuidelineSpecifiedDocumentContextParameter>")
         .append("<ram:ID>urn:cen.eu:en16931:2017</ram:ID>")
         .append("</ram:GuidelineSpecifiedDocumentContextParameter></rsm:ExchangedDocumentContext>\n");

        x.append("<rsm:ExchangedDocument>");
        el(x, "ram:ID", invoice.getInvoiceNumber());
        el(x, "ram:TypeCode", creditNote ? "381" : "380");
        x.append("<ram:IssueDateTime>").append(date(invoice.getIssueDate())).append("</ram:IssueDateTime>");
        if (!isBlank(invoice.getNotes())) {
            note(x, invoice.getNotes(), null);
        }
        note(x, "Pénalités de retard : 3 fois le taux d'intérêt légal (art. L441-10 du Code de commerce).", "PMD");
        note(x, "Indemnité forfaitaire pour frais de recouvrement : 40 € (art. D441-5 du Code de commerce).", "PMT");
        note(x, "Pas d'escompte en cas de règlement anticipé.", "AAB");
        x.append("</rsm:ExchangedDocument>\n");

        x.append("<rsm:SupplyChainTradeTransaction>\n");
        int lineId = 1;
        for (InvoiceLine line : lines) {
            BigDecimal rate = exempt ? BigDecimal.ZERO : rate(line);
            x.append("<ram:IncludedSupplyChainTradeLineItem>");
            x.append("<ram:AssociatedDocumentLineDocument>");
            el(x, "ram:LineID", String.valueOf(lineId++));
            x.append("</ram:AssociatedDocumentLineDocument>");
            x.append("<ram:SpecifiedTradeProduct>");
            el(x, "ram:Name", isBlank(line.getDescription()) ? "Prestation" : line.getDescription());
            x.append("</ram:SpecifiedTradeProduct>");
            x.append("<ram:SpecifiedLineTradeAgreement><ram:NetPriceProductTradePrice>");
            el(x, "ram:ChargeAmount", price(abs(line.getUnitPriceHt())));
            x.append("</ram:NetPriceProductTradePrice></ram:SpecifiedLineTradeAgreement>");
            x.append("<ram:SpecifiedLineTradeDelivery><ram:BilledQuantity unitCode=\"C62\">")
             .append(line.getQuantity() != null ? line.getQuantity().abs().stripTrailingZeros().toPlainString() : "1")
             .append("</ram:BilledQuantity></ram:SpecifiedLineTradeDelivery>");
            x.append("<ram:SpecifiedLineTradeSettlement>");
            tax(x, null, null, rate, exempt, false);
            x.append("<ram:SpecifiedTradeSettlementLineMonetarySummation>");
            el(x, "ram:LineTotalAmount", amount(abs(line.getTotalHt())));
            x.append("</ram:SpecifiedTradeSettlementLineMonetarySummation>");
            x.append("</ram:SpecifiedLineTradeSettlement>");
            x.append("</ram:IncludedSupplyChainTradeLineItem>\n");
        }

        x.append("<ram:ApplicableHeaderTradeAgreement>");
        seller(x, garage);
        buyer(x, client);
        x.append("</ram:ApplicableHeaderTradeAgreement>\n");

        x.append("<ram:ApplicableHeaderTradeDelivery/>\n");

        x.append("<ram:ApplicableHeaderTradeSettlement>");
        el(x, "ram:InvoiceCurrencyCode", "EUR");
        if (!isBlank(garage.getIban())) {
            x.append("<ram:SpecifiedTradeSettlementPaymentMeans>");
            el(x, "ram:TypeCode", "58");
            x.append("<ram:PayeePartyCreditorFinancialAccount>");
            el(x, "ram:IBANID", garage.getIban().replace(" ", "").toUpperCase());
            x.append("</ram:PayeePartyCreditorFinancialAccount>");
            if (!isBlank(garage.getBic())) {
                x.append("<ram:PayeeSpecifiedCreditorFinancialInstitution>");
                el(x, "ram:BICID", garage.getBic().replace(" ", "").toUpperCase());
                x.append("</ram:PayeeSpecifiedCreditorFinancialInstitution>");
            }
            x.append("</ram:SpecifiedTradeSettlementPaymentMeans>");
        }
        boolean onDebits = Boolean.TRUE.equals(garage.getVatOnDebits());
        for (Map.Entry<BigDecimal, BigDecimal[]> e : byRate.entrySet()) {
            tax(x, e.getValue()[1], e.getValue()[0], e.getKey(), exempt, onDebits);
        }
        // BR-CO-25 : un montant dû positif exige une échéance ou des conditions de paiement.
        x.append("<ram:SpecifiedTradePaymentTerms>");
        if (creditNote) {
            el(x, "ram:Description", "Avoir à déduire du prochain règlement ou à rembourser.");
        } else if (invoice.getDueDate() != null) {
            x.append("<ram:DueDateDateTime>").append(date(invoice.getDueDate())).append("</ram:DueDateDateTime>");
        } else {
            el(x, "ram:Description", "Payable à réception.");
        }
        x.append("</ram:SpecifiedTradePaymentTerms>");
        x.append("<ram:SpecifiedTradeSettlementHeaderMonetarySummation>");
        el(x, "ram:LineTotalAmount", amount(lineTotal));
        el(x, "ram:TaxBasisTotalAmount", amount(lineTotal));
        x.append("<ram:TaxTotalAmount currencyID=\"EUR\">").append(amount(taxTotal)).append("</ram:TaxTotalAmount>");
        el(x, "ram:GrandTotalAmount", amount(grandTotal));
        el(x, "ram:DuePayableAmount", amount(grandTotal));
        x.append("</ram:SpecifiedTradeSettlementHeaderMonetarySummation>");
        Invoice original = invoice.getCreditNoteForInvoice();
        if (creditNote && original != null && original.getInvoiceNumber() != null) {
            x.append("<ram:InvoiceReferencedDocument>");
            el(x, "ram:IssuerAssignedID", original.getInvoiceNumber());
            if (original.getIssueDate() != null) {
                x.append("<ram:FormattedIssueDateTime><qdt:DateTimeString format=\"102\">")
                 .append(original.getIssueDate().format(CII_DATE))
                 .append("</qdt:DateTimeString></ram:FormattedIssueDateTime>");
            }
            x.append("</ram:InvoiceReferencedDocument>");
        }
        x.append("</ram:ApplicableHeaderTradeSettlement>\n");

        x.append("</rsm:SupplyChainTradeTransaction>\n");
        x.append("</rsm:CrossIndustryInvoice>\n");
        return x.toString();
    }

    private void seller(StringBuilder x, Garage garage) {
        x.append("<ram:SellerTradeParty>");
        el(x, "ram:Name", garage.getName());
        String siren = siren(garage.getSiret());
        if (siren != null) {
            x.append("<ram:SpecifiedLegalOrganization><ram:ID schemeID=\"0002\">")
             .append(siren).append("</ram:ID></ram:SpecifiedLegalOrganization>");
        }
        address(x, garage.getZipCode(), garage.getAddressLine1(), garage.getAddressLine2(), garage.getCity());
        email(x, garage.getEmail());
        // BR-S-02 / BR-E-02 : le vendeur doit être identifiable fiscalement. Un atelier en franchise
        // sans n° de TVA est désigné par son SIREN comme identifiant fiscal local (schéma FC).
        if (!isBlank(garage.getTvaIntracommunautaire())) {
            x.append("<ram:SpecifiedTaxRegistration><ram:ID schemeID=\"VA\">")
             .append(esc(garage.getTvaIntracommunautaire().replace(" ", "").toUpperCase()))
             .append("</ram:ID></ram:SpecifiedTaxRegistration>");
        } else if (siren != null) {
            x.append("<ram:SpecifiedTaxRegistration><ram:ID schemeID=\"FC\">")
             .append(siren).append("</ram:ID></ram:SpecifiedTaxRegistration>");
        }
        x.append("</ram:SellerTradeParty>");
    }

    private void buyer(StringBuilder x, Client client) {
        x.append("<ram:BuyerTradeParty>");
        String person = ((nz(client.getFirstName()) + " " + nz(client.getLastName())).trim());
        el(x, "ram:Name", !isBlank(client.getCompanyName()) ? client.getCompanyName()
                : person.isEmpty() ? "Client" : person);
        if (!isBlank(client.getSiren())) {
            x.append("<ram:SpecifiedLegalOrganization><ram:ID schemeID=\"0002\">")
             .append(esc(client.getSiren())).append("</ram:ID></ram:SpecifiedLegalOrganization>");
        }
        address(x, client.getZipCode(), client.getAddressLine1(), null, client.getCity());
        email(x, client.getEmail());
        if (!isBlank(client.getVatNumber())) {
            x.append("<ram:SpecifiedTaxRegistration><ram:ID schemeID=\"VA\">")
             .append(esc(client.getVatNumber())).append("</ram:ID></ram:SpecifiedTaxRegistration>");
        }
        x.append("</ram:BuyerTradeParty>");
    }

    private void address(StringBuilder x, String zip, String line1, String line2, String city) {
        x.append("<ram:PostalTradeAddress>");
        if (!isBlank(zip)) el(x, "ram:PostcodeCode", zip);
        if (!isBlank(line1)) el(x, "ram:LineOne", line1);
        if (!isBlank(line2)) el(x, "ram:LineTwo", line2);
        if (!isBlank(city)) el(x, "ram:CityName", city);
        el(x, "ram:CountryID", "FR");
        x.append("</ram:PostalTradeAddress>");
    }

    private void email(StringBuilder x, String email) {
        if (isBlank(email)) return;
        x.append("<ram:URIUniversalCommunication><ram:URIID schemeID=\"EM\">")
         .append(esc(email.trim())).append("</ram:URIID></ram:URIUniversalCommunication>");
    }

    /**
     * One ApplicableTradeTax block. On a line, only the category and rate; in the header, the
     * amounts too. A 0 % rate is an exemption (category E), which EN 16931 requires to state why.
     */
    private void tax(StringBuilder x, BigDecimal calculated, BigDecimal basis, BigDecimal rate,
                     boolean franchise, boolean onDebits) {
        boolean header = basis != null;
        boolean zero = rate.signum() == 0;
        x.append("<ram:ApplicableTradeTax>");
        if (header) el(x, "ram:CalculatedAmount", amount(calculated));
        el(x, "ram:TypeCode", "VAT");
        if (header && zero) {
            el(x, "ram:ExemptionReason", franchise ? EXEMPTION_FRANCHISE_TEXT : "Exonération de TVA");
        }
        if (header) el(x, "ram:BasisAmount", amount(basis));
        el(x, "ram:CategoryCode", zero ? "E" : "S");
        if (header && zero && franchise) el(x, "ram:ExemptionReasonCode", EXEMPTION_FRANCHISE_CODE);
        // UNTDID 2475 « 5 » : TVA exigible à la date de la facture, c'est-à-dire l'option pour les débits.
        if (header && onDebits && !zero) el(x, "ram:DueDateTypeCode", "5");
        el(x, "ram:RateApplicablePercent", rate.setScale(2, RoundingMode.HALF_UP).toPlainString());
        x.append("</ram:ApplicableTradeTax>");
    }

    private static void note(StringBuilder x, String content, String subjectCode) {
        x.append("<ram:IncludedNote>");
        el(x, "ram:Content", content);
        if (subjectCode != null) el(x, "ram:SubjectCode", subjectCode);
        x.append("</ram:IncludedNote>");
    }

    private static void el(StringBuilder x, String name, String value) {
        x.append('<').append(name).append('>').append(esc(value)).append("</").append(name).append('>');
    }

    private static String date(LocalDate date) {
        return "<udt:DateTimeString format=\"102\">" + date.format(CII_DATE) + "</udt:DateTimeString>";
    }

    /** First 9 digits of the SIRET, or null when it is not a SIRET. */
    static String siren(String siret) {
        if (siret == null) return null;
        String digits = siret.replaceAll("\\s", "");
        return digits.matches("\\d{14}") || digits.matches("\\d{9}") ? digits.substring(0, 9) : null;
    }

    private static boolean isVatExempt(Garage garage) {
        return Boolean.TRUE.equals(garage.getVatExempt());
    }

    private static BigDecimal rate(InvoiceLine line) {
        return line.getTvaRate() != null ? line.getTvaRate().abs() : BigDecimal.ZERO;
    }

    private static BigDecimal abs(BigDecimal value) {
        return value != null ? value.abs() : BigDecimal.ZERO;
    }

    private static String amount(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String price(BigDecimal value) {
        BigDecimal v = value.stripTrailingZeros();
        return (v.scale() < 2 ? v.setScale(2, RoundingMode.UNNECESSARY) : v.setScale(Math.min(v.scale(), 4), RoundingMode.HALF_UP))
                .toPlainString();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String esc(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                default -> {
                    // Control characters other than tab / line breaks are illegal in XML 1.0.
                    if (c >= 0x20 || c == '\t' || c == '\n' || c == '\r') out.append(c);
                }
            }
        }
        return out.toString();
    }
}
