package com.monpetitatelier.service;

import com.monpetitatelier.config.DocumentSequenceSync;
import com.monpetitatelier.config.ShowcaseGarageSeeder;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.util.DemoSandbox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DemoSandboxServiceTest {

    private final ShowcaseGarageSeeder seeder = mock(ShowcaseGarageSeeder.class);
    private final GarageRepository garageRepository = mock(GarageRepository.class);
    private final GarageForceDeleteService forceDelete = mock(GarageForceDeleteService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(anyString())).thenReturn("{noop}x");
        when(seeder.seed(anyString(), any())).thenAnswer(inv -> {
            Garage garage = Garage.builder().build();
            garage.setId(UUID.randomUUID());
            return new ShowcaseGarageSeeder.Seeded(garage, User.builder().garage(garage).build());
        });
    }

    private DemoSandboxService service(boolean enabled, long maxActive) {
        return new DemoSandboxService(seeder, mock(DocumentSequenceSync.class), garageRepository, forceDelete,
                passwordEncoder, jdbcTemplate, mock(com.monpetitatelier.repository.DemoTrialRepository.class),
                enabled, 24, 3, maxActive);
    }

    @Test
    @DisplayName("Coupé par défaut : aucun atelier n'est créé")
    void disabledCreatesNothing() {
        assertThatThrownBy(() -> service(false, 200).create("1.2.3.4"))
                .isInstanceOf(DemoSandboxService.UnavailableException.class);
        verify(seeder, never()).seed(anyString(), any());
    }

    @Test
    @DisplayName("L'atelier créé est marqué d'essai, avec des comptes fictifs et une échéance à 24 h")
    void createsFlaggedSandbox() {
        service(true, 200).create("1.2.3.4");

        ArgumentCaptor<ShowcaseGarageSeeder.Identity> identity = ArgumentCaptor.forClass(ShowcaseGarageSeeder.Identity.class);
        verify(seeder).seed(anyString(), identity.capture());
        assertThat(identity.getValue().demo()).isTrue();
        assertThat(identity.getValue().slug()).startsWith("essai-");
        assertThat(identity.getValue().siret()).hasSize(14).startsWith("000").containsOnlyDigits();
        assertThat(List.of(identity.getValue().ownerEmail(), identity.getValue().mechanicEmail(),
                identity.getValue().clientAccountEmail())).allMatch(DemoSandbox::isSandboxEmail);
        assertThat(identity.getValue().demoExpiresAt())
                .isBetween(LocalDateTime.now().plusHours(23), LocalDateTime.now().plusHours(25));
    }

    @Test
    @DisplayName("Garage auto par défaut, atelier vélo sur demande")
    void bikeSandboxOnRequest() {
        DemoSandboxService service = service(true, 200);
        service.create("1.2.3.4");
        service.create("1.2.3.4", true);

        ArgumentCaptor<ShowcaseGarageSeeder.Identity> identity = ArgumentCaptor.forClass(ShowcaseGarageSeeder.Identity.class);
        verify(seeder, org.mockito.Mockito.times(2)).seed(anyString(), identity.capture());
        assertThat(identity.getAllValues()).extracting(ShowcaseGarageSeeder.Identity::bike).containsExactly(false, true);
        assertThat(identity.getAllValues().get(1).garageName()).isEqualTo("Atelier Rayon Vert");
        assertThat(identity.getAllValues().get(1).demo()).isTrue();
    }

    @Test
    @DisplayName("Au plus 3 ateliers par adresse IP et par jour")
    void limitsPerIp() {
        DemoSandboxService service = service(true, 200);
        service.create("1.2.3.4");
        service.create("1.2.3.4");
        service.create("1.2.3.4");
        assertThatThrownBy(() -> service.create("1.2.3.4"))
                .isInstanceOf(DemoSandboxService.UnavailableException.class);
        service.create("5.6.7.8");
    }

    @Test
    @DisplayName("Plafond global d'ateliers d'essai actifs")
    void limitsActiveSandboxes() {
        when(garageRepository.countByDemoTrue()).thenReturn(200L);
        assertThatThrownBy(() -> service(true, 200).create("1.2.3.4"))
                .isInstanceOf(DemoSandboxService.UnavailableException.class);
    }

    @Test
    @DisplayName("Les ateliers d'essai échus sont supprimés, avec leur journal")
    void deletesExpired() {
        UUID expired = UUID.randomUUID();
        when(garageRepository.findExpiredDemoGarageIds(any())).thenReturn(List.of(expired));

        assertThat(service(true, 200).deleteExpired()).isEqualTo(1);

        verify(jdbcTemplate).update(anyString(), eq(expired), eq(expired));
        verify(forceDelete).forceDeleteGarage(expired);
    }
}
