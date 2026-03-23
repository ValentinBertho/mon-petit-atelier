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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PdfGeneratorService {

    private final TemplateEngine templateEngine;
    private final AppProperties appProperties;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Value("${app.upload.base-url:/api/uploads}")
    private String uploadBaseUrl;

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
            context.setVariable("logoDataUrl", resolveLogoDataUrl(
                    repairOrder.getGarage() != null ? repairOrder.getGarage().getLogoUrl() : null));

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
            context.setVariable("logoDataUrl", resolveLogoDataUrl(
                    quote.getGarage() != null ? quote.getGarage().getLogoUrl() : null));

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
            context.setVariable("logoDataUrl", resolveLogoDataUrl(
                    invoice.getGarage() != null ? invoice.getGarage().getLogoUrl() : null));

            // Render HTML
            String html = templateEngine.process("pdf/invoice", context);

            // Convert HTML to PDF
            return convertHtmlToPdf(html);
        } catch (Exception e) {
            throw new RuntimeException("Error generating invoice PDF", e);
        }
    }

    /**
     * Converts a garage logoUrl to a base64 data URL so openhtmltopdf can embed it.
     * Strategy:
     *   1. Extract the filename and try to read from the local upload directory (fastest).
     *   2. If the file is not found locally AND the logoUrl is an absolute HTTP(S) URL,
     *      fetch the image over HTTP (handles production environments where the upload dir
     *      is a Docker volume mapped to a different path, or a CDN URL).
     * Returns null if the logo cannot be loaded — the PDF is still generated without it.
     */
    private String resolveLogoDataUrl(String logoUrl) {
        if (logoUrl == null || logoUrl.isBlank()) return null;
        try {
            // Determine the filename (last path segment)
            String filename;
            String prefix = uploadBaseUrl.endsWith("/") ? uploadBaseUrl : uploadBaseUrl + "/";
            if (logoUrl.startsWith(prefix)) {
                filename = logoUrl.substring(prefix.length());
            } else if (logoUrl.contains("/")) {
                filename = logoUrl.substring(logoUrl.lastIndexOf('/') + 1);
            } else {
                filename = logoUrl;
            }

            String extension = filename.contains(".")
                    ? filename.substring(filename.lastIndexOf('.') + 1).toLowerCase() : "png";
            String mimeType = switch (extension) {
                case "jpg", "jpeg" -> "image/jpeg";
                case "webp" -> "image/webp";
                default -> "image/png";
            };

            // 1. Try local filesystem first
            Path filePath = Paths.get(uploadDir, filename);
            if (Files.exists(filePath)) {
                byte[] bytes = Files.readAllBytes(filePath);
                return "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(bytes);
            }

            // 2. Fallback: fetch via HTTP (absolute URL or reconstruct from localhost)
            String fetchUrl;
            if (logoUrl.startsWith("http://") || logoUrl.startsWith("https://")) {
                fetchUrl = logoUrl;
            } else {
                // Relative URL → reconstruct as localhost
                String contextPath = "/api";
                String relativePath = logoUrl.startsWith(contextPath)
                        ? logoUrl.substring(contextPath.length()) : logoUrl;
                fetchUrl = "http://localhost:8080" + contextPath + relativePath;
            }
            try (InputStream in = URI.create(fetchUrl).toURL().openStream()) {
                byte[] bytes = in.readAllBytes();
                return "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(bytes);
            }

        } catch (Exception e) {
            log.warn("Impossible de charger le logo pour le PDF (url={}) : {}", logoUrl, e.getMessage());
            return null;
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
