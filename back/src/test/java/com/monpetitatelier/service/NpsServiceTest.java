package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.NpsResponse;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.NpsResponseRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.service.admin.CockpitScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Avis (NPS) : demandé au gérant après 30 jours, puis tous les 90 jours ; jamais ailleurs. */
class NpsServiceTest {

    private NpsResponseRepository repository;
    private UserRepository users;
    private CockpitScope scope;
    private NpsService service;
    private User owner;

    @BeforeEach
    void setUp() {
        repository = mock(NpsResponseRepository.class);
        users = mock(UserRepository.class);
        scope = mock(CockpitScope.class);
        when(scope.excludedGarageIds()).thenReturn(Set.of());
        service = new NpsService(repository, users, scope);
        Garage garage = Garage.builder().name("Garage du Port").demo(false).build();
        garage.setId(UUID.randomUUID());
        garage.setCreatedAt(LocalDateTime.now().minusDays(45));
        owner = User.builder().role(UserRole.GARAGE_OWNER).garage(garage).build();
        owner.setId(UUID.randomUUID());
        when(users.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(repository.findFirstByUserIdOrderByCreatedAtDesc(any())).thenReturn(Optional.empty());
    }

    private NpsResponse answeredDaysAgo(int days) {
        NpsResponse r = NpsResponse.builder().score(9).build();
        r.setCreatedAt(LocalDateTime.now().minusDays(days));
        return r;
    }

    @Test
    @DisplayName("Proposé au gérant à 30 jours, pas avant, pas en « voir en tant que », pas au mécanicien")
    void eligibility() {
        assertThat(service.shouldAsk(owner.getId(), false)).isTrue();
        assertThat(service.shouldAsk(owner.getId(), true)).isFalse();
        owner.getGarage().setCreatedAt(LocalDateTime.now().minusDays(10));
        assertThat(service.shouldAsk(owner.getId(), false)).isFalse();
        owner.getGarage().setCreatedAt(LocalDateTime.now().minusDays(45));
        owner.setRole(UserRole.MECHANIC);
        assertThat(service.shouldAsk(owner.getId(), false)).isFalse();
    }

    @Test
    @DisplayName("Après une réponse ou un « plus tard », pas de nouvelle demande avant 90 jours")
    void askAgainAfter90Days() {
        when(repository.findFirstByUserIdOrderByCreatedAtDesc(owner.getId())).thenReturn(Optional.of(answeredDaysAgo(20)));
        assertThat(service.shouldAsk(owner.getId(), false)).isFalse();
        when(repository.findFirstByUserIdOrderByCreatedAtDesc(owner.getId())).thenReturn(Optional.of(answeredDaysAgo(95)));
        assertThat(service.shouldAsk(owner.getId(), false)).isTrue();
    }

    @Test
    @DisplayName("Note de 0 à 10, refusée pendant un « voir en tant que » ; score NPS calculé")
    void answerAndScore() {
        assertThatThrownBy(() -> service.answer(owner.getId(), false, 11, null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.answer(owner.getId(), true, 9, null)).isInstanceOf(AccessDeniedException.class);
        service.answer(owner.getId(), false, 9, "  Pratique  ");
        verify(repository).save(argThat(r -> r.getScore() == 9 && "Pratique".equals(r.getComment())));

        assertThat(NpsService.npsScore(List.of())).isNull();
        // 2 promoteurs, 1 passif, 1 détracteur sur 4 : (50 % - 25 %) = 25
        assertThat(NpsService.npsScore(List.of(10, 9, 8, 3))).isEqualTo(25);
    }
}
