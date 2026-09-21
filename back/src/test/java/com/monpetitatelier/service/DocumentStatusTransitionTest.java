package com.monpetitatelier.service;

import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.InvoicePaymentRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Transitions de statut autorisées sur les factures et les ordres de réparation, éprouvées sur
 * <em>l'intégralité</em> du produit cartésien des statuts.
 *
 * <p>Une transition interdite qui passe fausse la comptabilité : une facture émise rétrogradée en
 * brouillon disparaît du chiffre d'affaires et de l'export FEC alors qu'elle a été remise au
 * client, et un OR facturé rouvert redevient modifiable après facturation. Le tableau ci-dessous
 * énonce les règles métier ; il est délibérément écrit à la main plutôt que dérivé des cartes de
 * transitions des services, pour qu'une modification de celles-ci se voie ici.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DocumentStatusTransitionTest {

    private static final UUID GARAGE_ID = UUID.randomUUID();
    private static final UUID DOCUMENT_ID = UUID.randomUUID();

    /**
     * Factures. {@code PATCH /{id}/status} ne sert qu'à suivre le règlement d'une facture déjà
     * émise :
     *
     * <ul>
     *   <li>{@code DRAFT} n'en sort pas — l'émission passe par « Finaliser la facture », qui pose
     *       le numéro légal, et l'annulation d'un brouillon par {@code cancelDraftInvoice}.</li>
     *   <li>Une facture émise ne redescend jamais en {@code DRAFT} ni en {@code CANCELLED} :
     *       seul un avoir l'annule (art. L123-22 du Code de commerce).</li>
     *   <li>{@code CANCELLED} est terminal.</li>
     *   <li>Entre {@code ISSUED}, {@code PARTIALLY_PAID}, {@code OVERDUE} et {@code PAID}, tout est
     *       permis : un règlement peut être corrigé, une facture repayée après remboursement.</li>
     * </ul>
     */
    private static final Map<InvoiceStatus, Set<InvoiceStatus>> LEGAL_INVOICE_TRANSITIONS =
            new EnumMap<>(Map.of(
                    InvoiceStatus.DRAFT, EnumSet.noneOf(InvoiceStatus.class),
                    InvoiceStatus.ISSUED, EnumSet.of(InvoiceStatus.PAID, InvoiceStatus.PARTIALLY_PAID, InvoiceStatus.OVERDUE),
                    InvoiceStatus.OVERDUE, EnumSet.of(InvoiceStatus.PAID, InvoiceStatus.PARTIALLY_PAID, InvoiceStatus.ISSUED),
                    InvoiceStatus.PARTIALLY_PAID, EnumSet.of(InvoiceStatus.PAID, InvoiceStatus.OVERDUE, InvoiceStatus.ISSUED),
                    InvoiceStatus.PAID, EnumSet.of(InvoiceStatus.ISSUED, InvoiceStatus.OVERDUE, InvoiceStatus.PARTIALLY_PAID),
                    InvoiceStatus.CANCELLED, EnumSet.noneOf(InvoiceStatus.class)));

    /**
     * Ordres de réparation. {@code INVOICED} et {@code CANCELLED} sont terminaux : un OR facturé
     * rouvert redeviendrait modifiable alors que ses lignes ont déjà servi à établir la facture.
     * {@code INVOICED} est en revanche atteignable depuis n'importe quel état de travail, la
     * facturation pouvant intervenir quel que soit l'avancement.
     */
    private static final Map<RepairOrderStatus, Set<RepairOrderStatus>> LEGAL_OR_TRANSITIONS =
            new EnumMap<>(Map.of(
                    RepairOrderStatus.DRAFT, EnumSet.of(RepairOrderStatus.PENDING, RepairOrderStatus.IN_PROGRESS, RepairOrderStatus.WAITING_PARTS, RepairOrderStatus.COMPLETED, RepairOrderStatus.INVOICED, RepairOrderStatus.CANCELLED),
                    RepairOrderStatus.PENDING, EnumSet.of(RepairOrderStatus.IN_PROGRESS, RepairOrderStatus.WAITING_PARTS, RepairOrderStatus.COMPLETED, RepairOrderStatus.INVOICED, RepairOrderStatus.CANCELLED),
                    RepairOrderStatus.IN_PROGRESS, EnumSet.of(RepairOrderStatus.WAITING_PARTS, RepairOrderStatus.COMPLETED, RepairOrderStatus.INVOICED, RepairOrderStatus.CANCELLED),
                    RepairOrderStatus.WAITING_PARTS, EnumSet.of(RepairOrderStatus.IN_PROGRESS, RepairOrderStatus.COMPLETED, RepairOrderStatus.INVOICED, RepairOrderStatus.CANCELLED),
                    RepairOrderStatus.COMPLETED, EnumSet.of(RepairOrderStatus.IN_PROGRESS, RepairOrderStatus.WAITING_PARTS, RepairOrderStatus.INVOICED, RepairOrderStatus.CANCELLED),
                    RepairOrderStatus.INVOICED, EnumSet.noneOf(RepairOrderStatus.class),
                    RepairOrderStatus.CANCELLED, EnumSet.noneOf(RepairOrderStatus.class)));

    @Mock private InvoiceRepository invoiceRepository;
    @Mock private InvoicePaymentRepository invoicePaymentRepository;
    @Mock private GarageRepository garageRepository;
    @Mock private RepairOrderRepository repairOrderRepository;
    @Mock private VehicleRepository vehicleRepository;

    @Mock private AuditLogService auditLogService;

    @InjectMocks private InvoiceService invoiceService;
    @InjectMocks private RepairOrderService repairOrderService;

    @BeforeEach
    void setUp() {
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(i -> i.getArgument(0));
        when(repairOrderRepository.save(any(RepairOrder.class))).thenAnswer(i -> i.getArgument(0));
    }

    static Stream<Arguments> invoicePairs() {
        return pairs(InvoiceStatus.values());
    }

    static Stream<Arguments> orderPairs() {
        return pairs(RepairOrderStatus.values());
    }

    private static <E extends Enum<E>> Stream<Arguments> pairs(E[] values) {
        return Arrays.stream(values).flatMap(from -> Arrays.stream(values)
                .filter(to -> to != from)
                .map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "Facture {0} → {1}")
    @MethodSource("invoicePairs")
    void invoiceStatusTransition(InvoiceStatus from, InvoiceStatus to) {
        Invoice invoice = Invoice.builder().invoiceNumber("FA-202609-0001").status(from).build();
        invoice.setId(DOCUMENT_ID);
        when(invoiceRepository.findByIdAndGarageId(DOCUMENT_ID, GARAGE_ID)).thenReturn(Optional.of(invoice));

        if (LEGAL_INVOICE_TRANSITIONS.get(from).contains(to)) {
            assertThat(invoiceService.updateInvoiceStatus(DOCUMENT_ID, GARAGE_ID, to).getStatus()).isEqualTo(to);
        } else {
            assertThatThrownBy(() -> invoiceService.updateInvoiceStatus(DOCUMENT_ID, GARAGE_ID, to))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Transition de statut interdite");
            assertThat(invoice.getStatus()).isEqualTo(from);
            verify(invoiceRepository, never()).save(any(Invoice.class));
        }
    }

    @ParameterizedTest(name = "OR {0} → {1}")
    @MethodSource("orderPairs")
    void repairOrderStatusTransition(RepairOrderStatus from, RepairOrderStatus to) {
        RepairOrder order = RepairOrder.builder().orderNumber("OR-20260907-0001").status(from).build();
        order.setId(DOCUMENT_ID);
        when(repairOrderRepository.findByIdAndGarageId(DOCUMENT_ID, GARAGE_ID)).thenReturn(Optional.of(order));

        if (LEGAL_OR_TRANSITIONS.get(from).contains(to)) {
            assertThat(repairOrderService.updateStatus(DOCUMENT_ID, GARAGE_ID, to, null).getStatus()).isEqualTo(to);
        } else {
            assertThatThrownBy(() -> repairOrderService.updateStatus(DOCUMENT_ID, GARAGE_ID, to, null))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Transition de statut interdite");
            assertThat(order.getStatus()).isEqualTo(from);
            verify(repairOrderRepository, never()).save(any(RepairOrder.class));
        }
    }

    @Test
    @DisplayName("Le tableau attendu couvre bien tous les statuts des deux entités")
    void expectationTablesAreExhaustive() {
        assertThat(LEGAL_INVOICE_TRANSITIONS.keySet()).containsExactlyInAnyOrder(InvoiceStatus.values());
        assertThat(LEGAL_OR_TRANSITIONS.keySet()).containsExactlyInAnyOrder(RepairOrderStatus.values());
    }
}
