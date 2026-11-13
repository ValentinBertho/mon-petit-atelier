package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.service.DemoSandboxGuard;
import com.monpetitatelier.util.DemoSandbox;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Un atelier d'essai ne doit pas pouvoir servir de relais d'e-mails : une adresse qu'un visiteur
 * y a saisie ne reçoit rien, mais le vrai client d'un vrai atelier continue de recevoir les siens.
 */
@JpaSliceTest
@Import(DemoSandboxGuard.class)
class DemoSandboxGuardTest {

    @Autowired private EntityManager em;
    @Autowired private DemoSandboxGuard guard;

    private Garage real;
    private Garage sandbox;

    @BeforeEach
    void setUp() {
        real = em.merge(JpaTestFixtures.garage("Garage Martin", "garage-martin"));
        Garage demo = JpaTestFixtures.garage("Garage des Tilleuls", "essai-abc");
        demo.setDemo(true);
        sandbox = em.merge(demo);
        em.flush();
    }

    @AfterEach
    void tearDown() {
        DemoSandbox.setActive(false);
    }

    private void clientAt(Garage garage, String email) {
        clientAt(garage, email, null);
    }

    private void clientAt(Garage garage, String email, User portalAccount) {
        Client client = JpaTestFixtures.client(garage, "Jean", "Martin");
        client.setEmail(email);
        client.setUser(portalAccount);
        client.getGarages().add(garage);
        em.persist(client);
        em.flush();
    }

    @Test
    @DisplayName("Une adresse saisie seulement dans un atelier d'essai ne reçoit rien")
    void addressOnlyKnownToSandboxIsSimulated() {
        clientAt(sandbox, "inconnu@gmail.com");
        assertThat(guard.shouldSimulateEmail(null, "Inconnu@Gmail.com")).isTrue();
    }

    @Test
    @DisplayName("L'espace client ouvert pour une fiche d'essai ne fait pas de l'adresse une vraie adresse")
    void portalAccountOfSandboxClientIsSimulated() {
        User account = em.merge(User.builder().email("inconnu@gmail.com").password("x")
                .firstName("Jean").lastName("Martin").role(UserRole.CLIENT).enabled(true).build());
        clientAt(sandbox, "inconnu@gmail.com", account);
        assertThat(guard.shouldSimulateEmail(null, "inconnu@gmail.com")).isTrue();
    }

    @Test
    @DisplayName("Le vrai client d'un vrai atelier reçoit ses e-mails même si un visiteur a recopié son adresse")
    void realClientKeepsReceiving() {
        clientAt(real, "vrai.client@gmail.com");
        clientAt(sandbox, "vrai.client@gmail.com");
        assertThat(guard.shouldSimulateEmail(null, "vrai.client@gmail.com")).isFalse();
        assertThat(guard.shouldSimulateEmail(null, "personne@gmail.com")).isFalse();
    }

    @Test
    @DisplayName("Tout envoi rattaché à l'atelier d'essai, ou parti d'une session d'essai, est simulé")
    void sandboxGarageAndSessionAreSimulated() {
        assertThat(guard.shouldSimulateEmail(sandbox.getId(), "vrai.client@gmail.com")).isTrue();
        assertThat(guard.shouldSimulateEmail(real.getId(), "vrai.client@gmail.com")).isFalse();
        assertThat(guard.shouldSimulate(sandbox.getId())).isTrue();

        DemoSandbox.setActive(true);
        assertThat(guard.shouldSimulateEmail(real.getId(), "vrai.client@gmail.com")).isTrue();
    }

    @Test
    @DisplayName("Rien ne part vers le domaine réservé aux comptes d'essai")
    void sandboxDomainIsSimulated() {
        assertThat(guard.shouldSimulateEmail(null, "gerant-x@" + DemoSandbox.EMAIL_DOMAIN)).isTrue();
    }
}
