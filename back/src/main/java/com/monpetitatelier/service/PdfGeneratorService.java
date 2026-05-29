package com.monpetitatelier.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.InspectionItemStatus;
import com.monpetitatelier.entity.enums.ReceptionItemStatus;
import com.monpetitatelier.repository.InspectionReportRepository;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.AllArgsConstructor;
import lombok.Data;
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
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PdfGeneratorService {

    private final TemplateEngine templateEngine;
    private final AppProperties appProperties;
    private final InspectionReportRepository inspectionReportRepository;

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

            // Inspection items (RED + ORANGE only)
            inspectionReportRepository.findByRepairOrderId(repairOrder.getId()).ifPresent(report -> {
                var alertItems = report.getItems().stream()
                        .filter(i -> i.getStatus() == InspectionItemStatus.RED || i.getStatus() == InspectionItemStatus.ORANGE)
                        .sorted(java.util.Comparator.comparing(i -> i.getStatus() == InspectionItemStatus.RED ? 0 : 1))
                        .toList();
                context.setVariable("inspectionItems", alertItems);
            });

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

            // Generate QR code pointing to client portal
            String portalUrl = appProperties.getUrl() + "/mon-espace";
            String qrCodeDataUrl = generateQrCodeDataUrl(portalUrl, 160);
            context.setVariable("qrCodeDataUrl", qrCodeDataUrl);
            context.setVariable("portalUrl", portalUrl);

            // Render HTML
            String html = templateEngine.process("pdf/quote", context);

            // Convert HTML to PDF
            return convertHtmlToPdf(html);
        } catch (Exception e) {
            throw new RuntimeException("Error generating quote PDF", e);
        }
    }

    public byte[] generateInvoicePdf(Invoice invoice) {
        boolean isCreditNote = invoice.getType() != null && invoice.getType().name().equals("CREDIT_NOTE");
        try {
            Context context = new Context();
            context.setVariable("invoiceNumber", invoice.getInvoiceNumber());
            context.setVariable("documentType", isCreditNote ? "AVOIR" : "FACTURE");
            context.setVariable("grandTotalLabel", isCreditNote ? "MONTANT DE L'AVOIR" : "NET À PAYER TTC");
            context.setVariable("originalInvoiceNumber",
                    isCreditNote && invoice.getCreditNoteForInvoice() != null
                            ? invoice.getCreditNoteForInvoice().getInvoiceNumber() : null);
            context.setVariable("status", invoice.getStatus());
            context.setVariable("createdAt", invoice.getCreatedAt());
            context.setVariable("issueDate", invoice.getIssueDate());
            context.setVariable("dueDate", invoice.getDueDate());
            context.setVariable("garage", invoice.getGarage());
            context.setVariable("client", invoice.getClient());
            context.setVariable("notes", invoice.getNotes());
            context.setVariable("logoDataUrl", resolveLogoDataUrl(
                    invoice.getGarage() != null ? invoice.getGarage().getLogoUrl() : null));

            if (isCreditNote) {
                // Display positive (absolute) values for avoirs
                context.setVariable("totalHt",  invoice.getTotalHt()  != null ? invoice.getTotalHt().abs()  : java.math.BigDecimal.ZERO);
                context.setVariable("totalTva", invoice.getTotalTva() != null ? invoice.getTotalTva().abs() : java.math.BigDecimal.ZERO);
                context.setVariable("totalTtc", invoice.getTotalTtc() != null ? invoice.getTotalTtc().abs() : java.math.BigDecimal.ZERO);
                if (invoice.getLines() != null) {
                    List<CreditNoteLineView> lineViews = invoice.getLines().stream()
                            .map(l -> new CreditNoteLineView(
                                    l.getDescription(),
                                    Math.abs(l.getQuantity()),
                                    l.getUnitPriceHt() != null ? l.getUnitPriceHt().abs() : java.math.BigDecimal.ZERO,
                                    l.getTvaRate() != null ? l.getTvaRate() : java.math.BigDecimal.ZERO,
                                    l.getTotalHt() != null ? l.getTotalHt().abs() : java.math.BigDecimal.ZERO,
                                    l.getTotalTtc() != null ? l.getTotalTtc().abs() : java.math.BigDecimal.ZERO))
                            .collect(java.util.stream.Collectors.toList());
                    context.setVariable("lines", lineViews);
                }
            } else {
                context.setVariable("totalHt", invoice.getTotalHt());
                context.setVariable("totalTva", invoice.getTotalTva());
                context.setVariable("totalTtc", invoice.getTotalTtc());
                context.setVariable("lines", invoice.getLines());
            }

            String portalUrl = appProperties.getUrl() + "/mon-espace";
            context.setVariable("qrCodeDataUrl", generateQrCodeDataUrl(portalUrl, 160));
            context.setVariable("portalUrl", portalUrl);

            return convertHtmlToPdf(templateEngine.process("pdf/invoice", context));
        } catch (Exception e) {
            throw new RuntimeException("Error generating invoice PDF", e);
        }
    }

    @Data @AllArgsConstructor
    public static class CreditNoteLineView {
        private String description;
        private int quantity;
        private java.math.BigDecimal unitPriceHt;
        private java.math.BigDecimal tvaRate;
        private java.math.BigDecimal totalHt;
        private java.math.BigDecimal totalTtc;
    }

    // ─── Inner DTOs used only by the Thymeleaf template ───────────────────────

    @Data @AllArgsConstructor
    public static class InspectionItemView {
        private String label;
        private String status;
        private String notes;
        private String photoDataUrl;
    }

    @Data @AllArgsConstructor
    public static class InspectionCategoryGroup {
        private String label;
        private List<InspectionItemView> items;
        private long alertCount;
    }

    // ──────────────────────────────────────────────────────────────────────────

    public byte[] generateInspectionReportPdf(InspectionReport report) {
        try {
            RepairOrder ro = report.getRepairOrder();
            Context context = new Context();
            context.setVariable("orderNumber", ro.getOrderNumber());
            context.setVariable("createdAt", report.getCreatedAt());
            context.setVariable("sentAt", report.getSentAt());
            context.setVariable("garage", ro.getGarage());
            context.setVariable("client", ro.getClient());
            context.setVariable("vehicle", ro.getVehicle());
            context.setVariable("generalNotes", report.getNotes());
            context.setVariable("logoDataUrl", resolveLogoDataUrl(
                    ro.getGarage() != null ? ro.getGarage().getLogoUrl() : null));

            // Count by status
            long countGreen  = report.getItems().stream().filter(i -> i.getStatus() == InspectionItemStatus.GREEN).count();
            long countOrange = report.getItems().stream().filter(i -> i.getStatus() == InspectionItemStatus.ORANGE).count();
            long countRed    = report.getItems().stream().filter(i -> i.getStatus() == InspectionItemStatus.RED).count();
            context.setVariable("countGreen",  countGreen);
            context.setVariable("countOrange", countOrange);
            context.setVariable("countRed",    countRed);

            // Group items by category preserving insertion order
            Map<String, InspectionCategoryGroup> groupMap = new LinkedHashMap<>();
            List<InspectionReportItem> sortedItems = report.getItems().stream()
                    .sorted(java.util.Comparator.comparingInt(InspectionReportItem::getSortOrder))
                    .toList();

            for (InspectionReportItem item : sortedItems) {
                String cat = item.getCategory().name();
                String catLabel = categoryLabel(cat);
                groupMap.computeIfAbsent(cat, k -> new InspectionCategoryGroup(catLabel, new ArrayList<>(), 0));

                String photoDataUrl = null;
                if (item.getPhotoUrl() != null && !item.getPhotoUrl().isBlank()) {
                    photoDataUrl = resolveLogoDataUrl(item.getPhotoUrl()); // reuse same helper
                }

                InspectionCategoryGroup group = groupMap.get(cat);
                group.getItems().add(new InspectionItemView(
                        item.getLabel(),
                        item.getStatus().name(),
                        item.getNotes(),
                        photoDataUrl
                ));
                if (item.getStatus() == InspectionItemStatus.ORANGE || item.getStatus() == InspectionItemStatus.RED) {
                    group.setAlertCount(group.getAlertCount() + 1);
                }
            }
            context.setVariable("categoryGroups", new ArrayList<>(groupMap.values()));

            String html = templateEngine.process("pdf/inspection-report", context);
            return convertHtmlToPdf(html);
        } catch (Exception e) {
            log.error("Error generating inspection report PDF: {}", e.getMessage(), e);
            throw new RuntimeException("Error generating inspection report PDF", e);
        }
    }

    // ─── Vehicle reception ────────────────────────────────────────────────────

    @Data @AllArgsConstructor
    public static class ReceptionItemView {
        private String label;
        private Object status;   // enum from VehicleReceptionItem.status (Thymeleaf reads .name())
        private String notes;
        private String photoDataUrl;
    }

    public byte[] generateVehicleReceptionPdf(VehicleReception reception) {
        try {
            Context context = new Context();

            // Short ID for display (8 first chars of UUID)
            String shortId = reception.getId() != null
                    ? reception.getId().toString().substring(0, 8).toUpperCase()
                    : "—";
            context.setVariable("receptionNumber", shortId);

            context.setVariable("reception", reception);
            context.setVariable("performedAt", reception.getPerformedAt());
            context.setVariable("garage", reception.getGarage());
            context.setVariable("client", reception.getClient());
            context.setVariable("vehicle", reception.getVehicle());
            context.setVariable("repairOrder", reception.getRepairOrder());
            context.setVariable("logoDataUrl", resolveLogoDataUrl(
                    reception.getGarage() != null ? reception.getGarage().getLogoUrl() : null));

            // Count by status
            long countOk         = reception.getItems().stream().filter(i -> i.getStatus() == ReceptionItemStatus.OK).count();
            long countDamaged    = reception.getItems().stream().filter(i -> i.getStatus() == ReceptionItemStatus.DAMAGED).count();
            long countMissing    = reception.getItems().stream().filter(i -> i.getStatus() == ReceptionItemStatus.MISSING).count();
            long countNotChecked = reception.getItems().stream().filter(i -> i.getStatus() == ReceptionItemStatus.NOT_CHECKED).count();
            context.setVariable("countOk", countOk);
            context.setVariable("countDamaged", countDamaged);
            context.setVariable("countMissing", countMissing);
            context.setVariable("countNotChecked", countNotChecked);

            // Group items by category preserving insertion order
            Map<String, List<ReceptionItemView>> categories = new LinkedHashMap<>();
            for (VehicleReceptionItem item : reception.getItems()) {
                String cat = item.getCategory() != null ? item.getCategory() : "Autre";
                String photoDataUrl = null;
                if (item.getPhotoUrl() != null && !item.getPhotoUrl().isBlank()) {
                    photoDataUrl = resolveLogoDataUrl(item.getPhotoUrl());
                }
                categories.computeIfAbsent(cat, k -> new ArrayList<>())
                        .add(new ReceptionItemView(
                                item.getLabel(),
                                item.getStatus(),
                                item.getNotes(),
                                photoDataUrl
                        ));
            }
            context.setVariable("categories", categories);

            String html = templateEngine.process("pdf/vehicle-reception", context);
            return convertHtmlToPdf(html);
        } catch (Exception e) {
            log.error("Error generating vehicle reception PDF: {}", e.getMessage(), e);
            throw new RuntimeException("Error generating vehicle reception PDF: " + e.getClass().getSimpleName() + " — " + e.getMessage(), e);
        }
    }

    private String categoryLabel(String category) {
        return switch (category) {
            case "TIRES"      -> "Pneumatiques";
            case "BRAKES"     -> "Freinage";
            case "LIGHTING"   -> "Éclairage";
            case "BODYWORK"   -> "Carrosserie";
            case "FLUIDS"     -> "Niveaux & Fluides";
            case "SUSPENSION" -> "Suspension";
            case "WINDSHIELD" -> "Vitrage";
            case "BATTERY"    -> "Batterie";
            default           -> "Autre";
        };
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

            // 1. Try local filesystem first (use absolute path for reliability in Docker)
            Path filePath = Paths.get(uploadDir).toAbsolutePath().resolve(filename);
            log.debug("Looking for logo at: {}", filePath);
            if (Files.exists(filePath)) {
                byte[] bytes = Files.readAllBytes(filePath);
                log.debug("Logo loaded from local filesystem: {}", filePath);
                return "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(bytes);
            }

            // 2. Fallback: fetch via HTTP only when logoUrl is an absolute URL
            if (logoUrl.startsWith("http://") || logoUrl.startsWith("https://")) {
                try (InputStream in = URI.create(logoUrl).toURL().openStream()) {
                    byte[] bytes = in.readAllBytes();
                    log.debug("Logo loaded via HTTP: {}", logoUrl);
                    return "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(bytes);
                }
            }

            log.warn("Logo file not found: checked local path={} (logoUrl={})", filePath, logoUrl);
            return null;

        } catch (Exception e) {
            log.warn("Impossible de charger le logo pour le PDF (url={}) : {}", logoUrl, e.getMessage());
            return null;
        }
    }

    /**
     * Generate a RGPD processing register PDF for the given garage.
     */
    public byte[] generateRgpdRegisterPdf(Garage garage) {
        String garageName = garage.getName() != null ? escapeHtml(garage.getName()) : "Mon Garage";
        String addrParts = java.util.stream.Stream.of(garage.getAddressLine1(), garage.getZipCode(), garage.getCity())
                .filter(s -> s != null && !s.isBlank())
                .collect(java.util.stream.Collectors.joining(", "));
        String garageAddress = addrParts.isBlank() ? "-" : escapeHtml(addrParts);
        String garageEmail = garage.getEmail() != null ? escapeHtml(garage.getEmail()) : "-";

        String html = """
            <!DOCTYPE html>
            <html>
            <head>
            <meta charset="UTF-8"/>
            <style>
              @page { margin: 20mm; @bottom-right { content: "Page " counter(page) " / " counter(pages); font-size: 8pt; color: #9CA3AF; } }
              body { font-family: Arial, sans-serif; font-size: 10pt; color: #1F2937; }
              h1 { font-size: 16pt; color: #E8531A; margin-bottom: 4px; }
              h2 { font-size: 11pt; color: #1E3A8A; border-bottom: 2px solid #E8531A; padding-bottom: 4px; margin-top: 24px; }
              .subtitle { font-size: 9pt; color: #6B7280; margin-bottom: 20px; }
              .meta-box { background: #F9FAFB; border: 1px solid #E5E7EB; border-radius: 6px; padding: 12px 16px; margin-bottom: 20px; font-size: 9pt; }
              .meta-row { display: flex; gap: 8px; margin-bottom: 4px; }
              .meta-label { font-weight: bold; min-width: 140px; }
              table { width: 100%%; border-collapse: collapse; margin-top: 12px; font-size: 9pt; }
              th { background: #1E3A8A; color: #fff; padding: 7px 10px; text-align: left; font-weight: 600; font-size: 8.5pt; }
              td { border: 1px solid #E5E7EB; padding: 7px 10px; vertical-align: top; }
              tr:nth-child(even) td { background: #F9FAFB; }
              .footer { margin-top: 30px; font-size: 8pt; color: #9CA3AF; border-top: 1px solid #E5E7EB; padding-top: 10px; }
            </style>
            </head>
            <body>
            <h1>Registre des activités de traitement</h1>
            <div class="subtitle">Article 30 du Règlement (UE) 2016/679 (RGPD) — Généré le %s</div>

            <div class="meta-box">
              <div class="meta-row"><span class="meta-label">Responsable du traitement :</span><span>%s</span></div>
              <div class="meta-row"><span class="meta-label">Adresse :</span><span>%s</span></div>
              <div class="meta-row"><span class="meta-label">Contact :</span><span>%s</span></div>
              <div class="meta-row"><span class="meta-label">DPO / Référent RGPD :</span><span>À compléter</span></div>
            </div>

            <h2>1. Gestion des clients</h2>
            <table>
              <tr><th>Champ</th><th>Valeur</th></tr>
              <tr><td>Finalité</td><td>Gestion de la relation client, suivi des dossiers, communication commerciale</td></tr>
              <tr><td>Base légale</td><td>Exécution du contrat (Art. 6.1.b) ; Intérêts légitimes (Art. 6.1.f)</td></tr>
              <tr><td>Données traitées</td><td>Nom, prénom, email, téléphone, adresse, consentement, historique des interactions</td></tr>
              <tr><td>Destinataires</td><td>Personnel du garage autorisé</td></tr>
              <tr><td>Durée de conservation</td><td>5 ans après la dernière interaction</td></tr>
              <tr><td>Transfert hors UE</td><td>Non</td></tr>
            </table>

            <h2>2. Gestion des rendez-vous</h2>
            <table>
              <tr><th>Champ</th><th>Valeur</th></tr>
              <tr><td>Finalité</td><td>Planification des interventions, rappels automatiques, gestion des disponibilités</td></tr>
              <tr><td>Base légale</td><td>Exécution du contrat (Art. 6.1.b)</td></tr>
              <tr><td>Données traitées</td><td>Coordonnées client, véhicule, date/heure du RDV, service demandé, notes</td></tr>
              <tr><td>Destinataires</td><td>Personnel du garage, mécanicien assigné</td></tr>
              <tr><td>Durée de conservation</td><td>5 ans</td></tr>
              <tr><td>Transfert hors UE</td><td>Non</td></tr>
            </table>

            <h2>3. Gestion des ordres de réparation et devis</h2>
            <table>
              <tr><th>Champ</th><th>Valeur</th></tr>
              <tr><td>Finalité</td><td>Suivi technique des véhicules, facturation, garantie légale</td></tr>
              <tr><td>Base légale</td><td>Exécution du contrat (Art. 6.1.b) ; Obligation légale (Art. 6.1.c)</td></tr>
              <tr><td>Données traitées</td><td>Coordonnées client, immatriculation, travaux réalisés, montants, signatures électroniques</td></tr>
              <tr><td>Destinataires</td><td>Personnel du garage, experts-comptables, organismes de contrôle</td></tr>
              <tr><td>Durée de conservation</td><td>10 ans (obligation comptable)</td></tr>
              <tr><td>Transfert hors UE</td><td>Non</td></tr>
            </table>

            <h2>4. Facturation et paiements</h2>
            <table>
              <tr><th>Champ</th><th>Valeur</th></tr>
              <tr><td>Finalité</td><td>Émission de factures, recouvrement, comptabilité</td></tr>
              <tr><td>Base légale</td><td>Obligation légale (Art. 6.1.c) ; Exécution du contrat (Art. 6.1.b)</td></tr>
              <tr><td>Données traitées</td><td>Coordonnées client, montants, modes de paiement, dates</td></tr>
              <tr><td>Destinataires</td><td>Personnel autorisé, expert-comptable, administration fiscale</td></tr>
              <tr><td>Durée de conservation</td><td>10 ans (Code de commerce)</td></tr>
              <tr><td>Transfert hors UE</td><td>Non</td></tr>
            </table>

            <h2>5. Communications et emails</h2>
            <table>
              <tr><th>Champ</th><th>Valeur</th></tr>
              <tr><td>Finalité</td><td>Envoi de confirmations, rappels, devis, factures par email</td></tr>
              <tr><td>Base légale</td><td>Exécution du contrat (Art. 6.1.b) ; Consentement pour les communications marketing (Art. 6.1.a)</td></tr>
              <tr><td>Données traitées</td><td>Adresse email, contenu des messages</td></tr>
              <tr><td>Destinataires</td><td>Prestataire d'envoi d'emails (Resend) — traitement en sous-traitance, DPA signé</td></tr>
              <tr><td>Durée de conservation</td><td>3 ans (logs) ; suppression immédiate sur désinscription</td></tr>
              <tr><td>Transfert hors UE</td><td>Encadré par les clauses contractuelles types de l'UE</td></tr>
            </table>

            <h2>6. Portail client et authentification</h2>
            <table>
              <tr><th>Champ</th><th>Valeur</th></tr>
              <tr><td>Finalité</td><td>Accès sécurisé au portail client, consultation des documents, suivi des interventions</td></tr>
              <tr><td>Base légale</td><td>Exécution du contrat (Art. 6.1.b)</td></tr>
              <tr><td>Données traitées</td><td>Email, lien magique d'authentification, journaux de connexion</td></tr>
              <tr><td>Destinataires</td><td>Personnel du garage autorisé</td></tr>
              <tr><td>Durée de conservation</td><td>Durée de la relation client + 1 an pour les journaux d'accès</td></tr>
              <tr><td>Transfert hors UE</td><td>Non</td></tr>
            </table>

            <div class="footer">
              Document généré automatiquement par Mon Petit Atelier — À conserver et mettre à jour régulièrement.
              Ce registre doit être tenu à disposition de la CNIL sur demande (Article 30 §4 RGPD).
            </div>
            </body>
            </html>
            """.formatted(
                java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                garageName,
                garageAddress,
                garageEmail
        );

        try {
            return convertHtmlToPdf(html);
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la génération du registre RGPD", e);
        }
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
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
