package com.monpetitatelier.repository;

import com.monpetitatelier.entity.BaseEntity;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cloisonnement multi-atelier : la deuxième ligne de défense, en base.
 *
 * <p>Le garde-fou d'autorisation ({@code GarageAccessValidator}) empêche un utilisateur du garage A
 * d'adresser une route du garage B. Ces requêtes-ci empêchent la faute inverse, plus discrète :
 * adresser une route de <em>son propre</em> garage en y glissant l'identifiant d'une ressource
 * appartenant à un autre — l'IDOR corrigé en v0.41, où les services chargeaient encore par
 * {@code findById} seul.
 */
@JpaSliceTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GarageScopedLookupTest {

    @Autowired private EntityManager em;
    @Autowired private QuoteRepository quoteRepository;
    @Autowired private RepairOrderRepository repairOrderRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private ClientRepository clientRepository;

    private Garage martin;
    private Garage dupont;
    private Client client;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        martin = em.merge(JpaTestFixtures.garage("Garage Martin & Fils", "garage-martin-fils"));
        dupont = em.merge(JpaTestFixtures.garage("Auto Service Dupont", "auto-service-dupont"));
        client = em.merge(JpaTestFixtures.client(martin, "Marie", "Durand"));
        vehicle = em.merge(JpaTestFixtures.vehicle(martin, client, "AA-123-BB"));
        em.flush();
    }

    /** Une ressource du garage Martin, et la requête scopée censée la protéger. */
    private Stream<Arguments> scopedResources() {
        return Stream.of(
                Arguments.of("Devis",
                        (java.util.function.Supplier<BaseEntity>) () ->
                                JpaTestFixtures.quote(martin, client, vehicle, "DEV-20260907-0001"),
                        (BiFunction<UUID, UUID, Optional<?>>) quoteRepository::findByIdAndGarageId),
                Arguments.of("Ordre de réparation",
                        (java.util.function.Supplier<BaseEntity>) () ->
                                JpaTestFixtures.repairOrder(martin, client, vehicle, "OR-20260907-0001"),
                        (BiFunction<UUID, UUID, Optional<?>>) repairOrderRepository::findByIdAndGarageId),
                Arguments.of("Facture",
                        (java.util.function.Supplier<BaseEntity>) () ->
                                JpaTestFixtures.invoice(martin, client, "FA-202609-0001"),
                        (BiFunction<UUID, UUID, Optional<?>>) invoiceRepository::findByIdAndGarageId),
                Arguments.of("Véhicule",
                        (java.util.function.Supplier<BaseEntity>) () ->
                                JpaTestFixtures.vehicle(martin, client, "EE-789-FF"),
                        (BiFunction<UUID, UUID, Optional<?>>) vehicleRepository::findByIdAndGarageId));
    }

    @ParameterizedTest(name = "{0} du garage Martin, lu depuis le garage Dupont")
    @MethodSource("scopedResources")
    @DisplayName("Une ressource n'est jamais lisible depuis un autre atelier")
    void resourceIsInvisibleFromAnotherGarage(String label,
                                              java.util.function.Supplier<BaseEntity> factory,
                                              BiFunction<UUID, UUID, Optional<?>> scopedLookup) {
        BaseEntity resource = factory.get();
        em.persist(resource);
        em.flush();
        UUID id = resource.getId();

        assertThat(scopedLookup.apply(id, martin.getId()))
                .as("%s : son propre atelier doit la voir, sinon le test ne prouve rien", label)
                .isPresent();
        assertThat(scopedLookup.apply(id, dupont.getId()))
                .as("%s : un autre atelier ne doit rien voir", label)
                .isEmpty();
    }

    @ParameterizedTest(name = "Client lu depuis {0}")
    @MethodSource("clientScopes")
    @DisplayName("Un client n'est visible que depuis les ateliers auxquels il est rattaché")
    void clientIsScopedByMembership(String label, boolean expectedVisible) {
        Garage target = "son atelier".equals(label) ? martin : dupont;
        client.getGarages().add(martin);
        em.merge(client);
        em.flush();
        em.clear();

        assertThat(clientRepository.findByIdAndGarageId(client.getId(), target.getId()).isPresent())
                .isEqualTo(expectedVisible);
    }

    static Stream<Arguments> clientScopes() {
        return Stream.of(Arguments.of("son atelier", true), Arguments.of("un autre atelier", false));
    }
}
