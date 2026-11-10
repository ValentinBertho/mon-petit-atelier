package com.monpetitatelier.service;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/**
 * Droit à l'oubli et journal d'audit : le seul endroit où les deux se contredisent.
 *
 * <p>{@code anonymizeClient} vide le journal du compte effacé ({@code deleteByUserId}). La trace
 * de l'effacement lui-même doit survivre — elle est donc écrite après — sans pour autant
 * réinscrire dans {@code audit_logs} l'identité qui vient d'en être retirée quand c'est le client
 * qui a demandé sa propre suppression.
 */
@ExtendWith(MockitoExtension.class)
class GdprAnonymizationAuditTest {

    @Mock private ClientRepository clientRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private RepairOrderRepository repairOrderRepository;
    @Mock private UserRepository userRepository;
    @Mock private MagicLinkRepository magicLinkRepository;
    @Mock private PushSubscriptionRepository pushSubscriptionRepository;
    @Mock private NotificationRepository notificationRepository;
    @Mock private AppointmentMessageRepository appointmentMessageRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private ConsentHistoryRepository consentHistoryRepository;
    @Mock private InspectionReportRepository inspectionReportRepository;
    @Mock private StorageService storageService;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private GdprService gdprService;

    private UUID clientId;
    private UUID clientUserId;

    @BeforeEach
    void setUp() {
        clientId = UUID.randomUUID();
        clientUserId = UUID.randomUUID();

        User account = new User();
        account.setId(clientUserId);
        account.setEmail("claire.dubois@example.fr");

        Client client = new Client();
        client.setId(clientId);
        client.setUser(account);

        when(clientRepository.findById(clientId)).thenReturn(Optional.of(client));
        lenient().when(vehicleRepository.findByClientId(clientId)).thenReturn(List.of());
        lenient().when(inspectionReportRepository.findByRepairOrderClientId(clientId)).thenReturn(List.of());
        lenient().when(magicLinkRepository.findByTargetId(clientId)).thenReturn(List.of());
        lenient().when(pushSubscriptionRepository.findByUser(any())).thenReturn(List.of());
    }

    @Test
    @DisplayName("Auto-suppression : l'entrée survit mais ne réinscrit pas l'identité effacée")
    void selfErasureIsLoggedWithoutTheErasedIdentity() {
        when(auditLogService.currentUserId()).thenReturn(clientUserId);

        gdprService.anonymizeClient(clientId);

        // Le journal du compte est bien vidé…
        verify(auditLogRepository).deleteByUserId(clientUserId);
        // …et la trace de l'effacement est posée sans acteur nommé.
        verify(auditLogService, never()).logCurrentUser(any(), any(), any(), any(), any());
        ArgumentCaptor<String> detail = ArgumentCaptor.forClass(String.class);
        verify(auditLogService).log(any(), isNull(), isNull(), eq("GDPR:CLIENT_ANONYMIZED"), eq("Client"),
                eq(clientId.toString()), detail.capture());
        assertThat(detail.getValue()).contains("demandé par le client lui-même");
    }

    @Test
    @DisplayName("Effacement par un tiers : l'atelier ou l'admin qui l'a déclenché est nommé")
    void erasureByAnotherActorNamesTheActor() {
        when(auditLogService.currentUserId()).thenReturn(UUID.randomUUID());

        gdprService.anonymizeClient(clientId);

        verify(auditLogService).logCurrentUser(any(), eq("GDPR:CLIENT_ANONYMIZED"), eq("Client"),
                eq(clientId.toString()), any());
        verify(auditLogService, never()).log(any(), isNull(), isNull(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Purge de rétention : l'entrée dit qu'aucun humain n'est à l'origine")
    void retentionPurgeIsLoggedWithoutActor() {
        when(auditLogService.currentUserId()).thenReturn(null);

        gdprService.anonymizeClient(clientId);

        ArgumentCaptor<String> detail = ArgumentCaptor.forClass(String.class);
        verify(auditLogService).log(any(), isNull(), isNull(), eq("GDPR:CLIENT_ANONYMIZED"), eq("Client"),
                eq(clientId.toString()), detail.capture());
        assertThat(detail.getValue()).contains("purge de rétention");
    }

    @Test
    @DisplayName("Fiche effacée dans un atelier : le compte portail reste actif pour les autres")
    void erasingOneGarageRecordKeepsThePortalAccountOfTheOthers() {
        Client erased = clientRepository.findById(clientId).orElseThrow();
        User account = erased.getUser();
        Client otherGarageRecord = new Client();
        otherGarageRecord.setId(UUID.randomUUID());
        otherGarageRecord.setUser(account);
        account.setEnabled(true);
        when(clientRepository.findByUserIdOrderByCreatedAtAsc(clientUserId))
                .thenReturn(List.of(erased, otherGarageRecord));
        when(auditLogService.currentUserId()).thenReturn(null);

        gdprService.anonymizeClient(clientId);

        assertThat(account.isEnabled()).isTrue();
        assertThat(erased.getUser()).isNull();
        verify(auditLogRepository, never()).deleteByUserId(any());
        verify(pushSubscriptionRepository, never()).deleteAll(any());
    }
}
