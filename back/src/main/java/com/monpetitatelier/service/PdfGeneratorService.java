package com.monpetitatelier.service;

import com.monpetitatelier.entity.*;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.io.ByteArrayOutputStream;

@Service
@RequiredArgsConstructor
public class PdfGeneratorService {

    private final TemplateEngine templateEngine;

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
}
