package com.monpetitatelier.service;

import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.monpetitatelier.entity.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PdfGeneratorService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public byte[] generateRepairOrderPdf(RepairOrder repairOrder) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try {
            PdfWriter writer = new PdfWriter(baos);
            PdfDocument pdf = new PdfDocument(writer);
            Document document = new Document(pdf);

            // Header
            document.add(new Paragraph("ORDRE DE RÉPARATION")
                    .setFontSize(20)
                    .setBold()
                    .setTextAlignment(TextAlignment.CENTER));

            document.add(new Paragraph("N° " + repairOrder.getOrderNumber())
                    .setFontSize(14)
                    .setTextAlignment(TextAlignment.CENTER)
                    .setMarginBottom(20));

            // Garage info
            Garage garage = repairOrder.getGarage();
            document.add(new Paragraph("Garage:")
                    .setFontSize(12)
                    .setBold());
            document.add(new Paragraph(garage.getName()));
            document.add(new Paragraph(garage.getAddressLine1()));
            document.add(new Paragraph(garage.getZipCode() + " " + garage.getCity()));
            if (garage.getPhone() != null) {
                document.add(new Paragraph("Tél: " + garage.getPhone()));
            }
            document.add(new Paragraph("\n"));

            // Client info
            Client client = repairOrder.getClient();
            document.add(new Paragraph("Client:")
                    .setFontSize(12)
                    .setBold());
            document.add(new Paragraph(client.getFirstName() + " " + client.getLastName()));
            if (client.getPhone() != null) {
                document.add(new Paragraph("Tél: " + client.getPhone()));
            }
            if (client.getEmail() != null) {
                document.add(new Paragraph("Email: " + client.getEmail()));
            }
            document.add(new Paragraph("\n"));

            // Vehicle info
            if (repairOrder.getVehicle() != null) {
                Vehicle vehicle = repairOrder.getVehicle();
                document.add(new Paragraph("Véhicule:")
                        .setFontSize(12)
                        .setBold());
                document.add(new Paragraph(vehicle.getBrand() + " " + vehicle.getModel()));
                document.add(new Paragraph("Immatriculation: " + vehicle.getRegistrationNumber()));
                if (vehicle.getMileage() != null) {
                    document.add(new Paragraph("Kilométrage: " + vehicle.getMileage() + " km"));
                }
                document.add(new Paragraph("\n"));
            }

            // Description
            if (repairOrder.getDescription() != null) {
                document.add(new Paragraph("Description:")
                        .setFontSize(12)
                        .setBold());
                document.add(new Paragraph(repairOrder.getDescription()));
                document.add(new Paragraph("\n"));
            }

            // Lines table
            if (repairOrder.getLines() != null && !repairOrder.getLines().isEmpty()) {
                document.add(new Paragraph("Détails:")
                        .setFontSize(12)
                        .setBold());

                Table table = new Table(UnitValue.createPercentArray(new float[]{4, 1, 1, 1}));
                table.setWidth(UnitValue.createPercentValue(100));

                // Header
                table.addHeaderCell(new Cell().add(new Paragraph("Description").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY));
                table.addHeaderCell(new Cell().add(new Paragraph("Qté").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY).setTextAlignment(TextAlignment.CENTER));
                table.addHeaderCell(new Cell().add(new Paragraph("P.U.").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY).setTextAlignment(TextAlignment.RIGHT));
                table.addHeaderCell(new Cell().add(new Paragraph("Total").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY).setTextAlignment(TextAlignment.RIGHT));

                // Lines
                for (RepairOrderLine line : repairOrder.getLines()) {
                    table.addCell(new Cell().add(new Paragraph(line.getDescription())));
                    table.addCell(new Cell().add(new Paragraph(String.valueOf(line.getQuantity()))).setTextAlignment(TextAlignment.CENTER));
                    table.addCell(new Cell().add(new Paragraph(formatAmount(line.getUnitPrice()))).setTextAlignment(TextAlignment.RIGHT));
                    table.addCell(new Cell().add(new Paragraph(formatAmount(line.getTotalPrice()))).setTextAlignment(TextAlignment.RIGHT));
                }

                document.add(table);
                document.add(new Paragraph("\n"));
            }

            // Total
            document.add(new Paragraph("Total: " + formatAmount(repairOrder.getTotalAmount()) + " €")
                    .setFontSize(14)
                    .setBold()
                    .setTextAlignment(TextAlignment.RIGHT));

            // Status and dates
            document.add(new Paragraph("\n"));
            document.add(new Paragraph("Statut: " + repairOrder.getStatus().name()));
            document.add(new Paragraph("Créé le: " + repairOrder.getCreatedAt().format(DATETIME_FORMATTER)));

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generating PDF", e);
        }
    }

    public byte[] generateQuotePdf(Quote quote) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try {
            PdfWriter writer = new PdfWriter(baos);
            PdfDocument pdf = new PdfDocument(writer);
            Document document = new Document(pdf);

            // Header
            document.add(new Paragraph("DEVIS")
                    .setFontSize(20)
                    .setBold()
                    .setTextAlignment(TextAlignment.CENTER));

            document.add(new Paragraph("N° " + quote.getQuoteNumber())
                    .setFontSize(14)
                    .setTextAlignment(TextAlignment.CENTER)
                    .setMarginBottom(20));

            // Garage info
            Garage garage = quote.getGarage();
            document.add(new Paragraph("Garage:")
                    .setFontSize(12)
                    .setBold());
            document.add(new Paragraph(garage.getName()));
            document.add(new Paragraph(garage.getAddressLine1()));
            document.add(new Paragraph(garage.getZipCode() + " " + garage.getCity()));
            if (garage.getPhone() != null) {
                document.add(new Paragraph("Tél: " + garage.getPhone()));
            }
            document.add(new Paragraph("\n"));

            // Client info
            Client client = quote.getClient();
            document.add(new Paragraph("Client:")
                    .setFontSize(12)
                    .setBold());
            document.add(new Paragraph(client.getFirstName() + " " + client.getLastName()));
            if (client.getPhone() != null) {
                document.add(new Paragraph("Tél: " + client.getPhone()));
            }
            document.add(new Paragraph("\n"));

            // Vehicle info
            if (quote.getVehicle() != null) {
                Vehicle vehicle = quote.getVehicle();
                document.add(new Paragraph("Véhicule:")
                        .setFontSize(12)
                        .setBold());
                document.add(new Paragraph(vehicle.getBrand() + " " + vehicle.getModel()));
                document.add(new Paragraph("Immatriculation: " + vehicle.getRegistrationNumber()));
                document.add(new Paragraph("\n"));
            }

            // Description
            if (quote.getDescription() != null) {
                document.add(new Paragraph("Description:")
                        .setFontSize(12)
                        .setBold());
                document.add(new Paragraph(quote.getDescription()));
                document.add(new Paragraph("\n"));
            }

            // Lines table
            if (quote.getLines() != null && !quote.getLines().isEmpty()) {
                document.add(new Paragraph("Détails:")
                        .setFontSize(12)
                        .setBold());

                Table table = new Table(UnitValue.createPercentArray(new float[]{4, 1, 1, 1}));
                table.setWidth(UnitValue.createPercentValue(100));

                // Header
                table.addHeaderCell(new Cell().add(new Paragraph("Description").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY));
                table.addHeaderCell(new Cell().add(new Paragraph("Qté").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY).setTextAlignment(TextAlignment.CENTER));
                table.addHeaderCell(new Cell().add(new Paragraph("P.U.").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY).setTextAlignment(TextAlignment.RIGHT));
                table.addHeaderCell(new Cell().add(new Paragraph("Total").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY).setTextAlignment(TextAlignment.RIGHT));

                // Lines
                for (QuoteLine line : quote.getLines()) {
                    table.addCell(new Cell().add(new Paragraph(line.getDescription())));
                    table.addCell(new Cell().add(new Paragraph(String.valueOf(line.getQuantity()))).setTextAlignment(TextAlignment.CENTER));
                    table.addCell(new Cell().add(new Paragraph(formatAmount(line.getUnitPrice()))).setTextAlignment(TextAlignment.RIGHT));
                    table.addCell(new Cell().add(new Paragraph(formatAmount(line.getTotalPrice()))).setTextAlignment(TextAlignment.RIGHT));
                }

                document.add(table);
                document.add(new Paragraph("\n"));
            }

            // Total
            document.add(new Paragraph("Total: " + formatAmount(quote.getTotalAmount()) + " €")
                    .setFontSize(14)
                    .setBold()
                    .setTextAlignment(TextAlignment.RIGHT));

            // Validity
            if (quote.getValidUntil() != null) {
                document.add(new Paragraph("\n"));
                document.add(new Paragraph("Valable jusqu'au: " + quote.getValidUntil().format(DATE_FORMATTER)));
            }

            // Status and dates
            document.add(new Paragraph("\n"));
            document.add(new Paragraph("Statut: " + quote.getStatus().name()));
            document.add(new Paragraph("Créé le: " + quote.getCreatedAt().format(DATETIME_FORMATTER)));

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generating PDF", e);
        }
    }

    public byte[] generateInvoicePdf(Invoice invoice) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try {
            PdfWriter writer = new PdfWriter(baos);
            PdfDocument pdf = new PdfDocument(writer);
            Document document = new Document(pdf);

            // Header
            document.add(new Paragraph("FACTURE")
                    .setFontSize(20)
                    .setBold()
                    .setTextAlignment(TextAlignment.CENTER));

            document.add(new Paragraph("N° " + invoice.getInvoiceNumber())
                    .setFontSize(14)
                    .setTextAlignment(TextAlignment.CENTER)
                    .setMarginBottom(20));

            // Garage info
            Garage garage = invoice.getGarage();
            document.add(new Paragraph("Garage:")
                    .setFontSize(12)
                    .setBold());
            document.add(new Paragraph(garage.getName()));
            document.add(new Paragraph(garage.getAddressLine1()));
            document.add(new Paragraph(garage.getZipCode() + " " + garage.getCity()));
            if (garage.getPhone() != null) {
                document.add(new Paragraph("Tél: " + garage.getPhone()));
            }
            document.add(new Paragraph("\n"));

            // Client info
            Client client = invoice.getClient();
            document.add(new Paragraph("Client:")
                    .setFontSize(12)
                    .setBold());
            document.add(new Paragraph(client.getFirstName() + " " + client.getLastName()));
            if (client.getAddressLine1() != null) {
                document.add(new Paragraph(client.getAddressLine1()));
            }
            if (client.getZipCode() != null && client.getCity() != null) {
                document.add(new Paragraph(client.getZipCode() + " " + client.getCity()));
            }
            if (client.getPhone() != null) {
                document.add(new Paragraph("Tél: " + client.getPhone()));
            }
            document.add(new Paragraph("\n"));

            // Dates
            document.add(new Paragraph("Date d'émission: " + invoice.getIssueDate().format(DATE_FORMATTER)));
            document.add(new Paragraph("Date d'échéance: " + invoice.getDueDate().format(DATE_FORMATTER)));
            document.add(new Paragraph("\n"));

            // Lines table
            if (invoice.getLines() != null && !invoice.getLines().isEmpty()) {
                Table table = new Table(UnitValue.createPercentArray(new float[]{4, 1, 1, 1}));
                table.setWidth(UnitValue.createPercentValue(100));

                // Header
                table.addHeaderCell(new Cell().add(new Paragraph("Description").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY));
                table.addHeaderCell(new Cell().add(new Paragraph("Qté").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY).setTextAlignment(TextAlignment.CENTER));
                table.addHeaderCell(new Cell().add(new Paragraph("P.U.").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY).setTextAlignment(TextAlignment.RIGHT));
                table.addHeaderCell(new Cell().add(new Paragraph("Total").setBold()).setBackgroundColor(ColorConstants.LIGHT_GRAY).setTextAlignment(TextAlignment.RIGHT));

                // Lines
                for (InvoiceLine line : invoice.getLines()) {
                    table.addCell(new Cell().add(new Paragraph(line.getDescription())));
                    table.addCell(new Cell().add(new Paragraph(String.valueOf(line.getQuantity()))).setTextAlignment(TextAlignment.CENTER));
                    table.addCell(new Cell().add(new Paragraph(formatAmount(line.getUnitPrice()))).setTextAlignment(TextAlignment.RIGHT));
                    table.addCell(new Cell().add(new Paragraph(formatAmount(line.getTotalPrice()))).setTextAlignment(TextAlignment.RIGHT));
                }

                document.add(table);
                document.add(new Paragraph("\n"));
            }

            // Total
            document.add(new Paragraph("Total: " + formatAmount(invoice.getTotalAmount()) + " €")
                    .setFontSize(14)
                    .setBold()
                    .setTextAlignment(TextAlignment.RIGHT));

            // Status
            document.add(new Paragraph("\n"));
            document.add(new Paragraph("Statut: " + invoice.getStatus().name()));

            if (invoice.getPaidDate() != null) {
                document.add(new Paragraph("Payée le: " + invoice.getPaidDate().format(DATE_FORMATTER)));
            }

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generating PDF", e);
        }
    }

    private String formatAmount(BigDecimal amount) {
        return String.format("%.2f", amount);
    }
}
