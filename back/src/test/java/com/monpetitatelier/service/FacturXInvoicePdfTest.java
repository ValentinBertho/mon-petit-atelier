package com.monpetitatelier.service;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.repository.InspectionReportRepository;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode;
import org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.monpetitatelier.service.FacturXServiceTest.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Renders the real invoice template, as sent to the client, and inspects the resulting file. */
class FacturXInvoicePdfTest {

    private final PdfGeneratorService pdf = pdfGenerator();

    @Test
    void issuedInvoiceIsAPdfA3WithTheFacturXAttachment() throws Exception {
        Invoice invoice = invoice(garage(false, "FR32123456789"), proClient());
        invoice.getLines().add(line("Vidange", 1, "80.00", "20.00"));
        invoice.getLines().add(line("Contrôle antipollution", 1, "30.00", "10.00"));

        byte[] bytes = pdf.generateInvoicePdf(invoice);
        keepForManualValidation("facturx-invoice.pdf", bytes);

        try (PDDocument doc = PDDocument.load(bytes)) {
            PDEmbeddedFilesNameTreeNode files = doc.getDocumentCatalog().getNames().getEmbeddedFiles();
            PDComplexFileSpecification spec = files.getNames().get("factur-x.xml");
            assertThat(spec).isNotNull();
            assertThat(spec.getCOSObject().getNameAsString(COSName.getPDFName("AFRelationship"))).isEqualTo("Data");
            String xml = new String(spec.getEmbeddedFile().toByteArray(), StandardCharsets.UTF_8);
            assertThat(xml).contains("<ram:ID>FAC-20261110-0001</ram:ID>");

            COSArray af = (COSArray) doc.getDocumentCatalog().getCOSObject().getDictionaryObject(COSName.getPDFName("AF"));
            assertThat(af.size()).isEqualTo(1);

            String xmp = new String(doc.getDocumentCatalog().getMetadata().toByteArray(), StandardCharsets.UTF_8);
            assertThat(xmp).contains("<pdfaid:part>3</pdfaid:part>", "<pdfaid:conformance>B</pdfaid:conformance>",
                    "<fx:ConformanceLevel>EN 16931</fx:ConformanceLevel>");
            assertThat(doc.getDocumentCatalog().getOutputIntents()).isNotEmpty();

            for (PDPage page : doc.getPages()) {
                for (COSName name : page.getResources().getFontNames()) {
                    PDFont font = page.getResources().getFont(name);
                    assertThat(font.isEmbedded()).as("police %s incorporée", font.getName()).isTrue();
                }
            }

            String text = new PDFTextStripper().getText(doc);
            assertThat(text).contains("Transports Monfort", "SIREN : 987654321",
                    "Livraisons de biens et prestations de services");
        }
    }

    @Test
    void creditNoteAndFranchiseInvoiceAreFacturXToo() throws Exception {
        Invoice original = invoice(garage(false, "FR32123456789"), proClient());
        Invoice credit = invoice(original.getGarage(), original.getClient());
        credit.setType(com.monpetitatelier.entity.enums.InvoiceType.CREDIT_NOTE);
        credit.setInvoiceNumber("AV-20261110-0001");
        credit.setCreditNoteForInvoice(original);
        credit.getLines().add(line("Vidange", -1, "-80.00", "20.00"));

        Invoice franchise = invoice(garage(true, null), privateClient());
        franchise.getLines().add(line("Réglage dérailleur", 1, "25.00", "0.00"));

        for (var entry : java.util.Map.of("facturx-avoir.pdf", credit, "facturx-franchise.pdf", franchise).entrySet()) {
            byte[] bytes = pdf.generateInvoicePdf(entry.getValue());
            keepForManualValidation(entry.getKey(), bytes);
            try (PDDocument doc = PDDocument.load(bytes)) {
                assertThat(doc.getDocumentCatalog().getNames().getEmbeddedFiles().getNames())
                        .containsKey("factur-x.xml");
            }
        }
    }

    @Test
    void draftInvoiceStaysAPlainPdf() throws Exception {
        Invoice invoice = invoice(garage(false, "FR32123456789"), privateClient());
        invoice.setStatus(InvoiceStatus.DRAFT);
        invoice.getLines().add(line("Vidange", 1, "80.00", "20.00"));

        try (PDDocument doc = PDDocument.load(pdf.generateInvoicePdf(invoice))) {
            assertThat(doc.getDocumentCatalog().getNames()).isNull();
        }
    }

    @Test
    void vatOnDebitsOptionIsPrintedOnTheInvoice() throws Exception {
        var garage = garage(false, "FR32123456789");
        garage.setVatOnDebits(true);
        Invoice invoice = invoice(garage, privateClient());
        invoice.getLines().add(line("Vidange", 1, "80.00", "20.00"));

        byte[] bytes = pdf.generateInvoicePdf(invoice);
        keepForManualValidation("facturx-debits.pdf", bytes);
        try (PDDocument doc = PDDocument.load(bytes)) {
            assertThat(new PDFTextStripper().getText(doc)).contains("paiement de la taxe", "après les débits");
        }
    }

    private static PdfGeneratorService pdfGenerator() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        AppProperties app = new AppProperties();
        app.setUrl("http://localhost:4200");
        return new PdfGeneratorService(engine, app, mock(InspectionReportRepository.class),
                mock(UploadedImageReader.class), new FacturXService(), new FacturXPdfAssembler());
    }

    /** Leaves the file in target/ so it can be checked with an external PDF/A validator. */
    private static void keepForManualValidation(String name, byte[] bytes) throws Exception {
        Path dir = Path.of("target", "facturx");
        Files.createDirectories(dir);
        Files.write(dir.resolve(name), bytes);
    }
}
