package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.AuthService;
import com.monpetitatelier.service.ClientService;
import com.monpetitatelier.service.ClientService.ClientCreationResult;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.MagicLinkService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Une fiche client par atelier.
 *
 * <p>Avant la migration 060, une personne cliente de deux ateliers n'avait qu'une fiche, partagée :
 * le garage Dupont voyait les notes internes du garage Martin, et changer l'e-mail ou le téléphone
 * chez l'un le changeait chez l'autre. Chaque atelier a désormais sa fiche ; seul le compte portail
 * est commun, pour que la personne retrouve ses deux ateliers au même endroit.
 */
@JpaSliceTest
@Import(ClientService.class)
class ClientRecordSeparationTest {

    private static final String EMAIL = "claire.monfort@example.fr";

    @Autowired private EntityManager em;
    @Autowired private ClientService clientService;
    @Autowired private ClientRepository clientRepository;

    @MockBean private PasswordEncoder passwordEncoder;
    @MockBean private AuthService authService;
    @MockBean private MagicLinkService magicLinkService;
    @MockBean private EmailService emailService;
    @MockBean private AuditLogService auditLogService;

    private Garage martin;
    private Garage dupont;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(anyString())).thenReturn("{noop}x");
        martin = em.merge(JpaTestFixtures.garage("Garage Martin & Fils", "garage-martin-fils"));
        dupont = em.merge(JpaTestFixtures.garage("Auto Service Dupont", "auto-service-dupont"));
        em.flush();
    }

    @Test
    @DisplayName("Une cliente connue de Martin reçoit sa propre fiche chez Dupont, sur le même compte portail")
    void sameEmailInAnotherGarageGetsItsOwnRecord() {
        Client atMartin = createAt(martin, "Cliente fidèle, paie toujours en retard");

        ClientCreationResult atDupont = clientService.createClient(dupont.getId(), newClient(null));

        assertThat(atDupont.wasExisting()).isFalse();
        assertThat(atDupont.client().getId()).isNotEqualTo(atMartin.getId());
        assertThat(atDupont.client().getGarages()).extracting(Garage::getId).containsExactly(dupont.getId());
        assertThat(atMartin.getGarages()).extracting(Garage::getId).containsExactly(martin.getId());
        // Rien de ce que Martin a saisi ne passe chez Dupont.
        assertThat(atDupont.client().getNotes()).isNull();
        // Un seul compte portail pour la personne.
        assertThat(atDupont.client().getUser()).isNotNull();
        assertThat(atDupont.client().getUser().getId()).isEqualTo(atMartin.getUser().getId());
        assertThat(clientRepository.findByUserIdOrderByCreatedAtAsc(atMartin.getUser().getId())).hasSize(2);
    }

    @Test
    @DisplayName("Ce que Dupont modifie sur sa fiche ne change rien chez Martin")
    void editsStayInTheirGarage() {
        Client atMartin = createAt(martin, "Note interne de Martin");
        Client atDupont = clientService.createClient(dupont.getId(), newClient(null)).client();

        Client updates = new Client();
        updates.setEmail("autre.adresse@example.fr");
        updates.setPhone("06 00 00 00 00");
        updates.setNotes("Note interne de Dupont");
        clientService.updateClient(atDupont.getId(), dupont.getId(), updates);
        em.flush();
        em.clear();

        Client martinRecord = clientService.getClientById(atMartin.getId(), martin.getId());
        assertThat(martinRecord.getEmail()).isEqualTo(EMAIL);
        assertThat(martinRecord.getPhone()).isEqualTo("06 11 22 33 44");
        assertThat(martinRecord.getNotes()).isEqualTo("Note interne de Martin");
    }

    @Test
    @DisplayName("Dupont n'atteint pas la fiche de Martin, même avec son identifiant")
    void anotherGarageRecordIsUnreachable() {
        Client atMartin = createAt(martin, "Note interne de Martin");

        assertThatThrownBy(() -> clientService.getClientById(atMartin.getId(), dupont.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(clientService.getClients(dupont.getId(), org.springframework.data.domain.Pageable.unpaged()))
                .isEmpty();
        assertThat(clientService.searchClients(dupont.getId(), "Monfort")).isEmpty();
    }

    @Test
    @DisplayName("Dans un même atelier, le même e-mail renvoie la fiche existante, archivée ou non")
    void sameEmailInTheSameGarageReturnsTheExistingRecord() {
        Client atMartin = createAt(martin, null);
        clientService.archiveClient(atMartin.getId(), martin.getId());
        em.flush();

        ClientCreationResult again = clientService.createClient(martin.getId(), newClient(null));

        assertThat(again.wasExisting()).isTrue();
        assertThat(again.client().getId()).isEqualTo(atMartin.getId());
    }

    private Client createAt(Garage garage, String notes) {
        Client created = clientService.createClient(garage.getId(), newClient(notes)).client();
        em.flush();
        return created;
    }

    private static Client newClient(String notes) {
        return Client.builder()
                .firstName("Claire")
                .lastName("Monfort")
                .email(EMAIL)
                .phone("06 11 22 33 44")
                .notes(notes)
                .build();
    }
}
