package com.monpetitatelier.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.*;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PdfGeneratorService {

    private final TemplateEngine templateEngine;
    private final AppProperties appProperties;

    public byte[] generateRepairOrderPdf(RepairOrder repairOrder) {
        try {
            // Prepare template context
            Context context = new Context();
            context.setVariable("orderNumber", repairOrder.getOrderNumber());
            context.setVariable("status", repairOrder.getStatus());
            context.setVariable("createdAt", repairOrder.getCreatedAt());
            context.setVariable("garage", repairOrder.getGarage());
            context.setVariable("client", repairOrder.getClient());
            context.setVariable("vehicle", repairOrder.getVehicle());
            context.setVariable("mechanic", repairOrder.getMechanic());
            context.setVariable("description", repairOrder.getDescription());
            context.setVariable("notes", repairOrder.getNotes());
            context.setVariable("lines", repairOrder.getLines());
            context.setVariable("laborHours", repairOrder.getLaborHours());
            context.setVariable("hourlyRate", repairOrder.getHourlyRate());
            context.setVariable("totalParts", repairOrder.getTotalParts());
            context.setVariable("totalLabor", repairOrder.getTotalLabor());
            context.setVariable("totalAmount", repairOrder.getTotalAmount());
            context.setVariable("clientSignatureUrl", repairOrder.getClientSignatureUrl());

            // Render HTML
            String html = templateEngine.process("pdf/repair-order", context);

            // Convert HTML to PDF
            return convertHtmlToPdf(html);
        } catch (Exception e) {
            throw new RuntimeException("Error generating repair order PDF", e);
        }
    }

    public byte[] generateQuotePdf(Quote quote) {
        try {
            // Prepare template context
            Context context = new Context();
            context.setVariable("quoteNumber", quote.getQuoteNumber());
            context.setVariable("status", quote.getStatus());
            context.setVariable("createdAt", quote.getCreatedAt());
            context.setVariable("validUntil", quote.getValidUntil());
            context.setVariable("garage", quote.getGarage());
            context.setVariable("client", quote.getClient());
            context.setVariable("vehicle", quote.getVehicle());
            context.setVariable("notes", quote.getNotes());
            context.setVariable("lines", quote.getLines());
            context.setVariable("totalHt", quote.getTotalHt());
            context.setVariable("totalTva", quote.getTotalTva());
            context.setVariable("totalTtc", quote.getTotalTtc());

            // Render HTML
            String html = templateEngine.process("pdf/quote", context);

            // Convert HTML to PDF
            return convertHtmlToPdf(html);
        } catch (Exception e) {
            throw new RuntimeException("Error generating quote PDF", e);
        }
    }

    public byte[] generateInvoicePdf(Invoice invoice) {
        try {
            // Prepare template context
            Context context = new Context();
            context.setVariable("invoiceNumber", invoice.getInvoiceNumber());
            context.setVariable("status", invoice.getStatus());
            context.setVariable("createdAt", invoice.getCreatedAt());
            context.setVariable("issueDate", invoice.getIssueDate());
            context.setVariable("dueDate", invoice.getDueDate());
            context.setVariable("garage", invoice.getGarage());
            context.setVariable("client", invoice.getClient());
            context.setVariable("notes", invoice.getNotes());
            context.setVariable("lines", invoice.getLines());
            context.setVariable("totalHt", invoice.getTotalHt());
            context.setVariable("totalTva", invoice.getTotalTva());
            context.setVariable("totalTtc", invoice.getTotalTtc());

            // Generate QR code pointing to client portal
            String portalUrl = appProperties.getUrl() + "/mon-espace";
            String qrCodeDataUrl = generateQrCodeDataUrl(portalUrl, 160);
            context.setVariable("qrCodeDataUrl", qrCodeDataUrl);
            context.setVariable("portalUrl", portalUrl);

            // Render HTML
            String html = templateEngine.process("pdf/invoice", context);

            // Convert HTML to PDF
            return convertHtmlToPdf(html);
        } catch (Exception e) {
            throw new RuntimeException("Error generating invoice PDF", e);
        }
    }

    /**
     * Convert HTML to PDF using openhtmltopdf
     */
    private byte[] convertHtmlToPdf(String html) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        PdfRendererBuilder builder = new PdfRendererBuilder();
        builder.useFastMode();
        builder.withHtmlContent(html, null);
        builder.toStream(baos);
        builder.run();

        return baos.toByteArray();
    }

    /**
     * Generate a QR code as a base64-encoded PNG data URL.
     */
    private String generateQrCodeDataUrl(String content, int size) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            Map<EncodeHintType, Object> hints = Map.of(
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                    EncodeHintType.MARGIN, 1
            );
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, size, size, hints);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", baos);
            String base64 = Base64.getEncoder().encodeToString(baos.toByteArray());
            return "data:image/png;base64," + base64;
        } catch (Exception e) {
            log.warn("Could not generate QR code for invoice PDF: {}", e.getMessage());
            return null;
        }
    }
}
