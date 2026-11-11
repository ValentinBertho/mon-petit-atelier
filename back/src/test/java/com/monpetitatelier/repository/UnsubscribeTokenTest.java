package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/** Sans jeton, le lien de désinscription des e-mails de relance est vide : chaque fiche doit en porter un. */
@JpaSliceTest
class UnsubscribeTokenTest {

    @Autowired private EntityManager em;
    @Autowired private ClientRepository clientRepository;

    @Test
    @DisplayName("Une fiche client reçoit un jeton de désinscription à sa création, propre à chaque fiche")
    void everyNewClientGetsItsOwnToken() {
        Garage garage = em.merge(JpaTestFixtures.garage("Garage Martin & Fils", "garage-martin-fils"));
        Client marie = em.merge(JpaTestFixtures.client(garage, "Marie", "Durand"));
        Client paul = em.merge(JpaTestFixtures.client(garage, "Paul", "Morel"));
        em.flush();

        assertThat(marie.getUnsubscribeToken()).matches("[0-9a-f]{64}");
        assertThat(paul.getUnsubscribeToken()).isNotEqualTo(marie.getUnsubscribeToken());
        assertThat(clientRepository.findByUnsubscribeToken(marie.getUnsubscribeToken()))
                .hasValueSatisfying(c -> assertThat(c.getId()).isEqualTo(marie.getId()));
    }
}
