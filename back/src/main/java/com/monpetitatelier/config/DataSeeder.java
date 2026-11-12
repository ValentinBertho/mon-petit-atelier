package com.monpetitatelier.config;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.*;
import com.monpetitatelier.repository.*;
import com.monpetitatelier.service.GarageModuleService;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Jeu de données de démonstration.
 *
 * <p>Activation par {@code app.features.seed-enabled}, à {@code true} hors production et à
 * {@code false} en production : le seul garde-fou historique était {@code userRepository.count() > 0},
 * qui ne protège pas une base de production vierge. L'opt-in explicite permet de conserver un jeu de
 * démonstration en production quand c'est voulu, sans qu'il apparaisse par accident.
 *
 * <p>Une seule différence en production, seeding activé : le mot de passe vient de
 * {@code app.seed.password} (le démarrage échoue s'il n'est pas défini) et n'est jamais journalisé.
 * Les comptes ADMIN plateforme sont créés comme ailleurs — ils donnent accès aux données de tous
 * les ateliers, à la suppression forcée de garage et à la RAZ, et n'ont pour seule protection en
 * production que la robustesse de {@code SEED_PASSWORD}.
 *
 * Comptes disponibles (mot de passe : Test1234!) :
 *   - admin@monpetitatelier.fr          (ADMIN)
 *   - pierre.martin@monpetitatelier.fr   (GARAGE_OWNER - Garage Martin & Fils)
 *   - lucas.bernard@monpetitatelier.fr   (MECHANIC     - Garage Martin & Fils)
 *   - meca@test.com                     (MECHANIC     - Garage Martin & Fils)
 *   - francois.dupont@monpetitatelier.fr (GARAGE_OWNER - Auto Service Dupont)
 *   - alexandre.roux@monpetitatelier.fr  (MECHANIC     - Auto Service Dupont)
 *   - marie.dupont@email.fr             (CLIENT      - Garage Martin & Fils)
 *   - sophie.moreau@email.fr            (CLIENT      - Garage Martin & Fils)
 *   - isabelle.garcia@email.fr          (CLIENT      - Auto Service Dupont)
 *
 * Atelier de présentation « Garage des Tilleuls » ({@link ShowcaseGarageSeeder}) :
 *   - demo@monpetitatelier.fr           (GARAGE_OWNER)
 *   - demo.meca@monpetitatelier.fr      (MECHANIC)
 *   - camille.durand@example.com        (CLIENT, espace client)
 *
 * Données seed (mars 2026) :
 *   - 3 garages · 10 users · 14 clients · 16 véhicules
 *   - 30+ rendez-vous (historique 3 mois + planning 3 semaines)
 *   - 11 OR · 11 devis · 10 factures · 18 notifications
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.features.seed-enabled", havingValue = "true")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final PasswordEncoder passwordEncoder;
    private final GarageRepository garageRepository;
    private final UserRepository userRepository;
    private final GarageServiceRepository garageServiceRepository;
    private final ClientRepository clientRepository;
    private final VehicleRepository vehicleRepository;
    private final AppointmentRepository appointmentRepository;
    private final AvailabilityRepository availabilityRepository;
    private final ClosureDayRepository closureDayRepository;
    private final RepairOrderRepository repairOrderRepository;
    private final QuoteRepository quoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final NotificationRepository notificationRepository;
    private final WorkshopCatalogItemRepository workshopCatalogItemRepository;
    private final GarageModuleService garageModuleService;
    private final ShowcaseGarageSeeder showcaseGarageSeeder;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;

    private static final String DEV_PASSWORD = "Test1234!";

    private final Environment environment;

    /** Mot de passe des comptes de démonstration. Obligatoire en production. */
    @Value("${app.seed.password:}")
    private String seedPassword;

    private boolean isProd() {
        return java.util.Arrays.asList(environment.getActiveProfiles()).contains("prod");
    }

    /**
     * En production, le mot de passe doit être fourni explicitement : un jeu de démonstration
     * accessible avec un mot de passe présent dans le dépôt vaut compte ouvert.
     */
    private String resolveSeedPassword() {
        if (seedPassword != null && !seedPassword.isBlank()) {
            return seedPassword;
        }
        if (isProd()) {
            throw new IllegalStateException(
                    "[SEED] app.features.seed-enabled=true en production sans app.seed.password. "
                    + "Définissez SEED_PASSWORD, ou désactivez le seeding.");
        }
        return DEV_PASSWORD;
    }

    /**
     * {@code @Transactional} est indispensable ici : {@code seedData()} porte l'annotation mais
     * l'appel ci-dessous est une auto-invocation, qui court-circuite le proxy Spring — le seeding
     * tournait donc sans transaction et {@code entityManager.flush()} levait une
     * TransactionRequiredException, laissant la base à moitié peuplée (et le démarrage suivant
     * sautait le seeding, la base n'étant plus vide). Le passage par le proxy rend aussi
     * l'insertion atomique : en cas d'échec, rien n'est écrit.
     */
    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Données de test déjà présentes, skip du seeding.");
            return;
        }
        seedData();
    }

    /**
     * Insère toutes les données de test.
     * Appelable directement depuis le service de reset BDD.
     */
    @Transactional
    public void seedData() {
        log.info("=== Insertion des données de test ===");
        LocalDate today = LocalDate.now();
        String yyyyMM = today.format(DateTimeFormatter.ofPattern("yyyyMM"));
        String yyyyMMdd = today.format(DateTimeFormatter.ofPattern("yyyyMMdd"));

        // Créneaux à venir pour les RDV : jours ouvrés (hors dimanche) de la semaine en
        // cours et de la semaine suivante, à partir d'aujourd'hui. Garantit un agenda de
        // test toujours rempli sur 2 semaines, quel que soit le jour où la RAZ est lancée.
        LocalDate weekStart = today.with(java.time.DayOfWeek.MONDAY);
        List<LocalDate> upcomingSlots = new java.util.ArrayList<>();
        for (int i = 0; i < 14; i++) {
            LocalDate d = weekStart.plusDays(i);
            if (!d.isBefore(today) && d.getDayOfWeek() != java.time.DayOfWeek.SUNDAY) {
                upcomingSlots.add(d);
            }
        }

        // ── Garages ──────────────────────────────────────────────
        Garage garage1 = garageRepository.save(Garage.builder()
                .name("Garage Martin & Fils")
                .siret("44012345600011")
                .slug("garage-martin-fils")
                // Sans médiateur, l'émission d'une facture est refusée (art. L616-1) : la démo
                // butait sur une erreur au premier « Finaliser ».
                .mediatorName("CM2C").mediatorUrl("https://www.cm2c.net")
                .onboardingCompleted(true)
                .addressLine1("15 Rue de la République")
                .zipCode("69001")
                .city("Lyon")
                .phone("04 78 12 34 56")
                .email("contact@garage-martin.fr")
                .description("Garage familial depuis 1985. Entretien, réparation et contrôle technique pour toutes marques.")
                .active(true)
                .subscriptionPlan("PRO")
                .defaultTvaRate(new BigDecimal("20.00"))
                .allowedTvaRates("0.00,5.50,10.00,20.00")
                .build());

        Garage garage2 = garageRepository.save(Garage.builder()
                .name("Auto Service Dupont")
                .siret("55098765400022")
                .slug("auto-service-dupont")
                // Sans médiateur, l'émission d'une facture est refusée (art. L616-1) : la démo
                // butait sur une erreur au premier « Finaliser ».
                .mediatorName("CM2C").mediatorUrl("https://www.cm2c.net")
                .onboardingCompleted(true)
                .addressLine1("42 Avenue des Champs")
                .addressLine2("Bâtiment B")
                .zipCode("75008")
                .city("Paris")
                .phone("01 42 56 78 90")
                .email("contact@auto-dupont.fr")
                .description("Spécialiste toutes marques. Diagnostic électronique, mécanique générale et carrosserie.")
                .active(true)
                .subscriptionPlan("STARTER")
                .defaultTvaRate(new BigDecimal("20.00"))
                .allowedTvaRates("0.00,10.00,20.00")
                .build());

        // Cycle shop garage
        Garage cycleGarage = garageRepository.save(Garage.builder()
                .name("L'Atelier du Cycle")
                .slug("atelier-du-cycle")
                // Sans médiateur, l'émission d'une facture est refusée (art. L616-1) : la démo
                // butait sur une erreur au premier « Finaliser ».
                .mediatorName("CM2C").mediatorUrl("https://www.cm2c.net")
                .onboardingCompleted(true)
                .siret("98765432100012")
                .addressLine1("5 rue du Velo")
                .zipCode("69001")
                .city("Lyon")
                .phone("04 72 00 00 00")
                .email("contact@atelier-du-cycle.fr")
                .description("Reparation et entretien de velos et cycles")
                .active(true)
                .garageType(GarageType.CYCLE)
                .subscriptionPlan("PRO")
                .defaultTvaRate(new BigDecimal("5.50"))
                .allowedTvaRates("0.00,5.50,10.00")
                .build());

        // Sans cette activation, les garages de démonstration sortent du seeding avec zéro module :
        // ModuleAccessInterceptor renvoie alors 403 sur l'agenda, les devis, les OR et les factures,
        // et le front masque les entrées correspondantes. La migration 046 ne couvre que les garages
        // déjà en base au moment où elle passe — sur une base vierge, elle ne voit rien.
        garageModuleService.initializeModulesForGarage(garage1);
        garageModuleService.initializeModulesForGarage(garage2);
        garageModuleService.initializeModulesForGarage(cycleGarage);

        log.info("  Garages créés : {}, {} et {}", garage1.getName(), garage2.getName(), cycleGarage.getName());

        // ── Utilisateurs ─────────────────────────────────────────
        String password = resolveSeedPassword();
        String encodedPassword = passwordEncoder.encode(password);

        // Comptes ADMIN plateforme, créés aussi en production. Le rôle ADMIN donne accès aux
        // données de TOUS les ateliers — y compris les vrais — à la suppression forcée de garage
        // et à la RAZ : en production ils ne tiennent que par la robustesse de SEED_PASSWORD.
        User admin = userRepository.save(User.builder()
                .email("admin@monpetitatelier.fr")
                .password(encodedPassword)
                .firstName("Admin")
                .lastName("Système")
                .role(UserRole.ADMIN)
                .enabled(true)
                .build());

        User owner1 = userRepository.save(User.builder()
                .email("pierre.martin@monpetitatelier.fr")
                .password(encodedPassword)
                .firstName("Pierre")
                .lastName("Martin")
                .phone("06 11 22 33 44")
                .role(UserRole.GARAGE_OWNER)
                .garage(garage1)
                .enabled(true)
                .build());

        User mechanic1 = userRepository.save(User.builder()
                .email("lucas.bernard@monpetitatelier.fr")
                .password(encodedPassword)
                .firstName("Lucas")
                .lastName("Bernard")
                .phone("06 22 33 44 55")
                .role(UserRole.MECHANIC)
                .garage(garage1)
                .enabled(true)
                .build());

        User owner2 = userRepository.save(User.builder()
                .email("francois.dupont@monpetitatelier.fr")
                .password(encodedPassword)
                .firstName("François")
                .lastName("Dupont")
                .phone("06 33 44 55 66")
                .role(UserRole.GARAGE_OWNER)
                .garage(garage2)
                .enabled(true)
                .build());

        User mechanic2 = userRepository.save(User.builder()
                .email("alexandre.roux@monpetitatelier.fr")
                .password(encodedPassword)
                .firstName("Alexandre")
                .lastName("Roux")
                .phone("06 44 55 66 77")
                .role(UserRole.MECHANIC)
                .garage(garage2)
                .enabled(true)
                .build());

        // Cycle shop owner
        User cycleOwner = userRepository.save(User.builder()
                .email("cycle@test.com")
                .password(encodedPassword)
                .firstName("Pierre")
                .lastName("Cycliste")
                .phone("06 11 22 33 44")
                .role(UserRole.GARAGE_OWNER)
                .garage(cycleGarage)
                .enabled(true)
                .build());

        // Cycle shop mechanic
        User cycleMechanic = userRepository.save(User.builder()
                .email("meca-cycle@test.com")
                .password(encodedPassword)
                .firstName("Louis")
                .lastName("Pedaleur")
                .phone("06 55 66 77 88")
                .role(UserRole.MECHANIC)
                .garage(cycleGarage)
                .enabled(true)
                .build());

        // Second compte ADMIN, créé dans les mêmes conditions que le premier.
        User adminTest = userRepository.save(User.builder()
                .email("admin@test.com")
                .password(encodedPassword)
                .firstName("Admin")
                .lastName("System")
                .role(UserRole.ADMIN)
                .enabled(true)
                .build());

        // Additional mechanic for garage 1
        User mechanic = userRepository.save(User.builder()
                .email("meca@test.com")
                .password(encodedPassword)
                .firstName("Jean")
                .lastName("Mecanicien")
                .phone("06 77 88 99 00")
                .role(UserRole.MECHANIC)
                .garage(garage1)
                .enabled(true)
                .build());

        // ── Clients avec comptes utilisateur ─────────────────────
        User clientUser1 = userRepository.save(User.builder()
                .email("marie.dupont@email.fr")
                .password(encodedPassword)
                .firstName("Marie")
                .lastName("Dupont")
                .phone("06 55 66 77 88")
                .role(UserRole.CLIENT)
                .enabled(true)
                .build());

        User clientUser2 = userRepository.save(User.builder()
                .email("sophie.moreau@email.fr")
                .password(encodedPassword)
                .firstName("Sophie")
                .lastName("Moreau")
                .phone("06 77 88 99 00")
                .role(UserRole.CLIENT)
                .enabled(true)
                .build());

        User clientUser3 = userRepository.save(User.builder()
                .email("isabelle.garcia@email.fr")
                .password(encodedPassword)
                .firstName("Isabelle")
                .lastName("Garcia")
                .phone("06 99 00 11 22")
                .role(UserRole.CLIENT)
                .enabled(true)
                .build());

        // Cliente de deux ateliers : une fiche par atelier, un seul compte portail.
        User clientUser4 = userRepository.save(User.builder()
                .email("fleet@monfort-logistique.fr")
                .password(encodedPassword)
                .firstName("Claire")
                .lastName("Monfort")
                .phone("01 84 23 45 67")
                .role(UserRole.CLIENT)
                .enabled(true)
                .build());

        if (isProd()) {
            log.info("  Utilisateurs créés : 2 ADMIN + staff + clients de démonstration "
                    + "(mot de passe : SEED_PASSWORD)");
        } else {
            log.info("  Utilisateurs créés : 5 staff + 3 clients (mot de passe : {})", password);
        }

        // ── Services Garage 1 ────────────────────────────────────
        GarageService sVidange1 = saveService(garage1, "Vidange + filtre", "Vidange huile moteur et remplacement filtre à huile", 45, "59.90");
        GarageService sFreins1 = saveService(garage1, "Remplacement plaquettes de frein", "Plaquettes avant ou arrière, contrôle disques", 90, "149.00");
        GarageService sPneus1 = saveService(garage1, "Montage pneus (x4)", "Démontage, montage, équilibrage de 4 pneus", 60, "60.00");
        GarageService sCT1 = saveService(garage1, "Contrôle technique", "Contrôle technique obligatoire véhicule léger", 45, "79.90");
        GarageService sClim1 = saveService(garage1, "Recharge climatisation", "Contrôle d'étanchéité et recharge gaz R134a/R1234yf", 60, "89.00");
        GarageService sDistrib1 = saveService(garage1, "Kit distribution", "Remplacement courroie ou chaîne de distribution + galets", 240, "450.00");
        GarageService sDiag1 = saveService(garage1, "Diagnostic électronique", "Lecture codes défaut, analyse et rapport", 30, "39.90");
        GarageService sCarross1 = saveService(garage1, "Carrosserie / débosselage", "Réparation bosses et rayures, peinture", 180, "350.00");

        // ── Services Garage 2 ────────────────────────────────────
        GarageService sVidange2 = saveService(garage2, "Vidange standard", "Huile moteur + filtre à huile", 30, "49.90");
        GarageService sFreins2 = saveService(garage2, "Freins complets", "Plaquettes + disques avant", 120, "289.00");
        GarageService sEmbray2 = saveService(garage2, "Remplacement embrayage", "Kit embrayage complet + volant moteur si nécessaire", 300, "650.00");
        GarageService sEchap2 = saveService(garage2, "Ligne d'échappement", "Diagnostic et remplacement éléments défectueux", 90, "199.00");
        GarageService sSusp2 = saveService(garage2, "Amortisseurs (paire)", "Remplacement amortisseurs avant ou arrière", 120, "249.00");

        // ── Services Cycle Shop ────────────────────────────────
        GarageService cycleRepair = GarageService.builder()
                .name("Reparation crevaison")
                .description("Reparation ou remplacement de chambre a air")
                .durationMinutes(30)
                .estimatedPrice(BigDecimal.valueOf(15))
                .active(true)
                .garage(cycleGarage)
                .build();
        garageServiceRepository.save(cycleRepair);

        GarageService cycleRevision = GarageService.builder()
                .name("Revision complete velo")
                .description("Verification freins, derailleurs, pneus, cables")
                .durationMinutes(60)
                .estimatedPrice(BigDecimal.valueOf(45))
                .active(true)
                .garage(cycleGarage)
                .build();
        garageServiceRepository.save(cycleRevision);

        log.info("  Services créés : {} pour garage 1, {} pour garage 2, {} pour cycle shop", 8, 5, 2);

        // ── Catalogue atelier ───────────────────────────────────
        saveCatalogItem(garage1, "Huile moteur 5W30 5L", "Bidon 5 litres huile moteur", "28.50", "20.00", "PART", true);
        saveCatalogItem(garage1, "Filtre à huile", "Filtre compatible véhicules courants", "8.90", "20.00", "PART", true);
        saveCatalogItem(garage1, "Filtre à air", "Filtre à air standard", "5.10", "20.00", "PART", true);
        saveCatalogItem(garage1, "Main d'oeuvre standard (1h)", "Taux atelier mécanique", "55.00", "20.00", "LABOR", true);
        saveCatalogItem(garage1, "Contrôle pollution", "Mesure des émissions et rapport", "39.00", "10.00", "OTHER", true);
        saveCatalogItem(garage1, "Prêt véhicule de courtoisie", "Forfait journée", "0.00", "0.00", "OTHER", false);

        saveCatalogItem(garage2, "Kit embrayage complet", "Kit embrayage complet toutes marques", "320.00", "20.00", "PART", true);
        saveCatalogItem(garage2, "Volant moteur bimasse", "Remplacement volant moteur", "180.00", "20.00", "PART", true);
        saveCatalogItem(garage2, "Main d'oeuvre intervention lourde", "Forfait 1h intervention lourde", "65.00", "20.00", "LABOR", true);
        saveCatalogItem(garage2, "Diagnostic valise électronique", "Lecture et suppression défauts", "49.00", "10.00", "OTHER", true);

        saveCatalogItem(cycleGarage, "Chambre à air 700x25", "Pièce vélo route", "8.00", "5.50", "PART", true);
        saveCatalogItem(cycleGarage, "Patins de frein vélo", "Jeu de patins avant/arrière", "12.00", "5.50", "PART", true);
        saveCatalogItem(cycleGarage, "Main d'oeuvre atelier vélo (30 min)", "Intervention atelier cycle", "22.00", "5.50", "LABOR", true);
        saveCatalogItem(cycleGarage, "Réglage de sécurité offert", "Contrôle rapide offert", "0.00", "0.00", "OTHER", true);

        log.info("  Articles catalogue créés : {}", 14);

        // ── Clients Garage 1 ─────────────────────────────────────
        Client cMarie = Client.builder()
                .firstName("Marie").lastName("Dupont")
                .email("marie.dupont@email.fr").phone("06 55 66 77 88")
                .addressLine1("8 Rue Victor Hugo").zipCode("69002").city("Lyon")
                .notes("Cliente fidèle depuis 2019").consentGiven(true).user(clientUser1).build();
        cMarie.getGarages().add(garage1);
        cMarie = clientRepository.save(cMarie);

        Client cJeanPaul = Client.builder()
                .firstName("Jean-Paul").lastName("Lefebvre")
                .email("jp.lefebvre@email.fr").phone("06 66 77 88 99")
                .addressLine1("22 Boulevard Gambetta").zipCode("69003").city("Lyon")
                .consentGiven(true).build();
        cJeanPaul.getGarages().add(garage1);
        cJeanPaul = clientRepository.save(cJeanPaul);

        Client cSophie = Client.builder()
                .firstName("Sophie").lastName("Moreau")
                .email("sophie.moreau@email.fr").phone("06 77 88 99 00")
                .addressLine1("5 Place Bellecour").zipCode("69002").city("Lyon")
                .notes("Préfère être contactée par SMS").consentGiven(true).user(clientUser2).build();
        cSophie.getGarages().add(garage1);
        cSophie = clientRepository.save(cSophie);

        Client cThomas = Client.builder()
                .firstName("Thomas").lastName("Petit")
                .email("thomas.petit@email.fr").phone("06 88 99 00 11")
                .addressLine1("17 Rue de la Barre").zipCode("69001").city("Lyon")
                .consentGiven(false).build();
        cThomas.getGarages().add(garage1);
        cThomas = clientRepository.save(cThomas);

        // ── Clients Garage 2 ─────────────────────────────────────
        Client cIsabelle = Client.builder()
                .firstName("Isabelle").lastName("Garcia")
                .email("isabelle.garcia@email.fr").phone("06 99 00 11 22")
                .addressLine1("10 Rue du Faubourg Saint-Honoré").zipCode("75008").city("Paris")
                .consentGiven(true).user(clientUser3).build();
        cIsabelle.getGarages().add(garage2);
        cIsabelle = clientRepository.save(cIsabelle);

        Client cNicolas = Client.builder()
                .firstName("Nicolas").lastName("Robert")
                .email("nicolas.robert@email.fr").phone("07 00 11 22 33")
                .addressLine1("33 Avenue Montaigne").zipCode("75008").city("Paris")
                .notes("Flotte de 3 véhicules professionnels").consentGiven(true).build();
        cNicolas.getGarages().add(garage2);
        cNicolas = clientRepository.save(cNicolas);

        Client cCamille = Client.builder()
                .firstName("Camille").lastName("Fournier")
                .email("camille.fournier@email.fr").phone("07 11 22 33 44")
                .addressLine1("56 Rue de Rivoli").zipCode("75004").city("Paris")
                .consentGiven(true).build();
        cCamille.getGarages().add(garage2);
        cCamille = clientRepository.save(cCamille);

        Client cLaura = Client.builder()
                .firstName("Laura").lastName("Chevalier")
                .email("laura.chevalier@email.fr").phone("07 22 33 44 55")
                .addressLine1("2 Rue des Marronniers").zipCode("69100").city("Villeurbanne")
                .notes("Véhicule de société, a besoin de factures détaillées")
                .consentGiven(true).build();
        cLaura.getGarages().add(garage1);
        cLaura = clientRepository.save(cLaura);

        Client cYanis = Client.builder()
                .firstName("Yanis").lastName("Benali")
                .email("yanis.benali@email.fr").phone("07 33 44 55 66")
                .addressLine1("18 Rue de Rennes").zipCode("75006").city("Paris")
                .consentGiven(true).build();
        cYanis.getGarages().add(garage2);
        cYanis = clientRepository.save(cYanis);

        Client cEntreprise = Client.builder()
                .firstName("Claire").lastName("Monfort")
                .email("fleet@monfort-logistique.fr").phone("01 84 23 45 67")
                .addressLine1("120 Boulevard Ney").zipCode("75018").city("Paris")
                .notes("Compte flotte (4 véhicules utilitaires)")
                .consentGiven(true).user(clientUser4).build();
        cEntreprise.getGarages().add(garage1);
        cEntreprise = clientRepository.save(cEntreprise);

        // La même cliente chez Dupont : sa propre fiche, ses propres notes, même compte portail.
        Client cEntreprise2 = Client.builder()
                .firstName("Claire").lastName("Monfort")
                .email("fleet@monfort-logistique.fr").phone("01 84 23 45 67")
                .addressLine1("120 Boulevard Ney").zipCode("75018").city("Paris")
                .notes("Utilitaires Peugeot Partner, passer par l'accueil")
                .consentGiven(true).user(clientUser4).build();
        cEntreprise2.getGarages().add(garage2);
        cEntreprise2 = clientRepository.save(cEntreprise2);

        // ── Client Cycle Shop ────────────────────────────────────
        Client cycleClient = Client.builder()
                .firstName("Marie")
                .lastName("Velo")
                .email("marie.velo@email.com")
                .phone("06 99 88 77 66")
                .build();
        cycleClient.getGarages().add(cycleGarage);
        cycleClient = clientRepository.save(cycleClient);

        log.info("  Clients créés : 4 pour garage 1, 3 pour garage 2, 1 pour cycle shop");

        // ── Véhicules Garage 1 ───────────────────────────────────
        Vehicle vClio = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("AB-123-CD").brand("Renault").model("Clio V")
                .year(2021).fuelType("Essence").mileage(42000)
                .nextMotDate(LocalDate.now().plusMonths(8))
                .nextServiceDate(LocalDate.now().plusMonths(2))
                .client(cMarie).garage(garage1).build());

        Vehicle v208 = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("EF-456-GH").brand("Peugeot").model("208")
                .year(2020).fuelType("Diesel").mileage(67000)
                .nextMotDate(LocalDate.now().plusMonths(3))
                .client(cMarie).garage(garage1).build());

        Vehicle vC3 = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("IJ-789-KL").brand("Citroën").model("C3 Aircross")
                .year(2022).fuelType("Essence").mileage(28000)
                .nextMotDate(LocalDate.now().plusYears(1))
                .nextServiceDate(LocalDate.now().plusMonths(4))
                .client(cJeanPaul).garage(garage1).build());

        Vehicle vBMW = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("MN-012-OP").brand("BMW").model("Série 3 (G20)")
                .year(2019).fuelType("Diesel").mileage(95000)
                .nextMotDate(LocalDate.now().minusMonths(1))
                .notes("CT à refaire, dépassé d'un mois")
                .client(cSophie).garage(garage1).build());

        Vehicle vMegane = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("QR-345-ST").brand("Renault").model("Mégane IV")
                .year(2018).fuelType("Diesel").mileage(112000)
                .nextServiceDate(LocalDate.now().minusWeeks(2))
                .notes("Vidange en retard")
                .client(cThomas).garage(garage1).build());

        // ── Véhicules Garage 2 ───────────────────────────────────
        Vehicle vGolf = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("UV-678-WX").brand("Volkswagen").model("Golf VIII")
                .year(2023).fuelType("Hybride").mileage(15000)
                .nextMotDate(LocalDate.now().plusYears(2))
                .client(cIsabelle).garage(garage2).build());

        Vehicle vA3 = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("YZ-901-AB").brand("Audi").model("A3 Sportback")
                .year(2020).fuelType("Essence").mileage(58000)
                .nextMotDate(LocalDate.now().plusMonths(5))
                .client(cNicolas).garage(garage2).build());

        Vehicle vYaris = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("CD-234-EF").brand("Toyota").model("Yaris")
                .year(2021).fuelType("Hybride").mileage(35000)
                .nextMotDate(LocalDate.now().plusMonths(14))
                .client(cCamille).garage(garage2).build());

        // ── Véhicule Cycle Shop ───────────────────────────────────
        Vehicle bike = Vehicle.builder()
                .brand("Giant")
                .model("Escape 3")
                .year(2023)
                .serialNumber("GNT2023ESC3001")
                .vehicleType(VehicleType.CYCLE)
                .notes("Velo de ville, cadre taille M")
                .client(cycleClient)
                .garage(cycleGarage)
                .build();
        vehicleRepository.save(bike);

        Vehicle vFiesta = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("FG-556-RL").brand("Ford").model("Fiesta")
                .year(2017).fuelType("Essence").mileage(119500)
                .nextMotDate(LocalDate.now().plusMonths(1))
                .nextServiceDate(LocalDate.now().minusDays(10))
                .notes("Priorité entretien: usage intensif urbain")
                .client(cLaura).garage(garage1).build());

        Vehicle vSprinter = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("FL-902-MT").brand("Mercedes").model("Sprinter")
                .year(2022).fuelType("Diesel").mileage(84500)
                .nextServiceDate(LocalDate.now().plusWeeks(2))
                .client(cEntreprise).garage(garage1).build());

        Vehicle vMini = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("HJ-778-QL").brand("Mini").model("Cooper")
                .year(2018).fuelType("Essence").mileage(74000)
                .nextMotDate(LocalDate.now().plusMonths(2))
                .client(cYanis).garage(garage2).build());

        Vehicle vPartner = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("LK-431-ZN").brand("Peugeot").model("Partner")
                .year(2021).fuelType("Diesel").mileage(98500)
                .nextServiceDate(LocalDate.now().plusMonths(1))
                .notes("Véhicule flotte - intervention rapide demandée")
                .client(cEntreprise2).garage(garage2).build());

        vehicleRepository.save(Vehicle.builder()
                .brand("B'Twin")
                .model("Riverside 500")
                .year(2022)
                .serialNumber("BTW2022RIV5002")
                .vehicleType(VehicleType.CYCLE)
                .notes("VTC utilisé quotidiennement")
                .client(cycleClient)
                .garage(cycleGarage)
                .build());

        log.info("  Véhicules créés : 5 pour garage 1, 3 pour garage 2, 1 pour cycle shop");

        // ── Disponibilités Garage 1 (Lun-Ven 8h-12h/14h-18h max 2 simultanés, Sam 8h-12h) ──
        for (DayOfWeekFlag day : List.of(DayOfWeekFlag.MONDAY, DayOfWeekFlag.TUESDAY,
                DayOfWeekFlag.WEDNESDAY, DayOfWeekFlag.THURSDAY, DayOfWeekFlag.FRIDAY)) {
            saveAvailability(garage1, day, "08:00", "12:00", 30, 1);
            saveAvailability(garage1, day, "14:00", "18:00", 30, 2); // 2 postes l'après-midi
        }
        saveAvailability(garage1, DayOfWeekFlag.SATURDAY, "08:00", "12:00", 30, 1);

        // ── Disponibilités Garage 2 (Lun-Ven 9h-12h30/14h-18h30) ──
        for (DayOfWeekFlag day : List.of(DayOfWeekFlag.MONDAY, DayOfWeekFlag.TUESDAY,
                DayOfWeekFlag.WEDNESDAY, DayOfWeekFlag.THURSDAY, DayOfWeekFlag.FRIDAY)) {
            saveAvailability(garage2, day, "09:00", "12:30", 30, 1);
            saveAvailability(garage2, day, "14:00", "18:30", 30, 1);
        }

        // ── Disponibilités Cycle Shop (Mar-Sam 10h-13h / 14h-18h) ──
        for (DayOfWeekFlag day : List.of(DayOfWeekFlag.TUESDAY, DayOfWeekFlag.WEDNESDAY,
                DayOfWeekFlag.THURSDAY, DayOfWeekFlag.FRIDAY, DayOfWeekFlag.SATURDAY)) {
            saveAvailability(cycleGarage, day, "10:00", "13:00", 30, 1);
            saveAvailability(cycleGarage, day, "14:00", "18:00", 30, 1);
        }

        log.info("  Disponibilités créées");

        // ── Jours de fermeture ───────────────────────────────────
        int year = LocalDate.now().getYear();
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year, 1, 1)).reason("Jour de l'an").garage(garage1).build());
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year, 5, 1)).reason("Fête du travail").garage(garage1).build());
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year, 7, 14)).reason("Fête nationale").garage(garage1).build());
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year, 8, 15)).reason("Assomption").garage(garage1).build());
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year, 12, 25)).reason("Noël").garage(garage1).build());
        // Fermeture annuelle garage 1
        for (int d = 1; d <= 15; d++) {
            closureDayRepository.save(ClosureDay.builder()
                    .closureDate(LocalDate.of(year, 8, d))
                    .reason("Fermeture annuelle")
                    .garage(garage1).build());
        }
        // Garage 2 : mêmes fériés
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year, 1, 1)).reason("Jour de l'an").garage(garage2).build());
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year, 5, 1)).reason("Fête du travail").garage(garage2).build());
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year, 12, 25)).reason("Noël").garage(garage2).build());

        log.info("  Jours de fermeture créés");

        // ── Rendez-vous Garage 1 ─────────────────────────────────

        // RDV passés (terminés)
        Appointment apt1 = saveAppointment(garage1, cMarie, vClio, sVidange1, mechanic1,
                today.minusDays(10), LocalTime.of(9, 0), AppointmentStatus.COMPLETED,
                "Vidange effectuée, RAS", "Merci de vérifier aussi les essuie-glaces");

        Appointment apt2 = saveAppointment(garage1, cJeanPaul, vC3, sFreins1, mechanic1,
                today.minusDays(7), LocalTime.of(14, 0), AppointmentStatus.COMPLETED,
                "Plaquettes avant remplacées. Disques en bon état.", null);

        Appointment apt3 = saveAppointment(garage1, cSophie, vBMW, sCT1, mechanic1,
                today.minusDays(3), LocalTime.of(10, 0), AppointmentStatus.COMPLETED,
                "CT OK avec observations mineures (usure pneus AR)", null);

        // RDV aujourd'hui
        Appointment apt4 = saveAppointment(garage1, cThomas, vMegane, sVidange1, mechanic1,
                today, LocalTime.of(9, 0), AppointmentStatus.CONFIRMED,
                null, "Véhicule fait un bruit au démarrage à froid");

        Appointment apt5 = saveAppointment(garage1, cMarie, v208, sDiag1, mechanic1,
                today, LocalTime.of(11, 0), AppointmentStatus.IN_PROGRESS,
                "Diagnostic en cours, voyant moteur allumé", null);

        // RDV futurs
        Appointment apt6 = saveAppointment(garage1, cSophie, vBMW, sDistrib1, mechanic1,
                upcoming(upcomingSlots, 0), LocalTime.of(8, 0), AppointmentStatus.CONFIRMED,
                null, "Kit distribution à remplacer, kilométrage élevé");

        Appointment apt7 = saveAppointment(garage1, cJeanPaul, vC3, sClim1, mechanic1,
                upcoming(upcomingSlots, 1), LocalTime.of(14, 0), AppointmentStatus.PENDING,
                null, "La clim ne refroidit plus du tout");

        Appointment apt8 = saveAppointment(garage1, cMarie, vClio, sPneus1, mechanic1,
                upcoming(upcomingSlots, 2), LocalTime.of(10, 0), AppointmentStatus.PENDING,
                null, "Pneus hiver → été");

        // RDV annulé
        saveAppointment(garage1, cThomas, vMegane, sCarross1, mechanic1,
                today.minusDays(1), LocalTime.of(14, 0), AppointmentStatus.CANCELLED,
                "Client a annulé - report à planifier", "Finalement je reporte");

        // ── Rendez-vous Garage 2 ─────────────────────────────────
        Appointment apt10 = saveAppointment(garage2, cIsabelle, vGolf, sVidange2, mechanic2,
                today.minusDays(5), LocalTime.of(10, 0), AppointmentStatus.COMPLETED,
                "Vidange effectuée, niveau liquide de frein vérifié", null);

        saveAppointment(garage2, cNicolas, vA3, sFreins2, mechanic2,
                upcoming(upcomingSlots, 3), LocalTime.of(9, 0), AppointmentStatus.CONFIRMED,
                null, "Bruit de grincement au freinage");

        saveAppointment(garage2, cCamille, vYaris, sVidange2, mechanic2,
                upcoming(upcomingSlots, 4), LocalTime.of(14, 30), AppointmentStatus.PENDING,
                null, null);

        saveAppointment(garage1, cLaura, vFiesta, sDiag1, mechanic,
                today.minusDays(12), LocalTime.of(8, 30), AppointmentStatus.COMPLETED,
                "Batterie changée après diagnostic défaut alternateur", "Le voyant batterie s'allume de façon intermittente");

        saveAppointment(garage1, cEntreprise, vSprinter, sFreins1, mechanic,
                upcoming(upcomingSlots, 5), LocalTime.of(15, 0), AppointmentStatus.CONFIRMED,
                null, "Le véhicule est immobilisé la nuit, intervention souhaitée l'après-midi");

        saveAppointment(garage2, cYanis, vMini, sEmbray2, mechanic2,
                upcoming(upcomingSlots, 6), LocalTime.of(10, 30), AppointmentStatus.PENDING,
                null, "Pédale d'embrayage dure et vibration en 2e");

        saveAppointment(garage2, cEntreprise2, vPartner, sSusp2, mechanic2,
                today.minusDays(2), LocalTime.of(16, 0), AppointmentStatus.CANCELLED,
                "Pièces non disponibles, reprogrammation nécessaire", "Je préfère reporter après réception des pièces");

        saveAppointment(cycleGarage, cycleClient, bike, cycleRevision, cycleMechanic,
                upcoming(upcomingSlots, 7), LocalTime.of(11, 0), AppointmentStatus.CONFIRMED,
                null, "Préparer le vélo pour un trajet longue distance");

        saveAppointment(cycleGarage, cycleClient, bike, cycleRepair, cycleMechanic,
                today.minusDays(6), LocalTime.of(9, 30), AppointmentStatus.COMPLETED,
                "Chambre à air remplacée + contrôle pression", null);

        // ── RDV supplémentaires (semaine en cours + semaine suivante) ─────────────
        // Garage 1 (test de concurrence l'après-midi avec 2 postes)
        saveAppointment(garage1, cLaura, vFiesta, sFreins1, mechanic1,
                upcoming(upcomingSlots, 8), LocalTime.of(14, 0), AppointmentStatus.PENDING,
                null, "Grincement frein gauche arrière");
        saveAppointment(garage1, cThomas, vMegane, sPneus1, mechanic,
                upcoming(upcomingSlots, 8), LocalTime.of(14, 0), AppointmentStatus.CONFIRMED,
                null, "Passage pneus été"); // même créneau 14h — test concurrence (max 2)
        saveAppointment(garage1, cEntreprise, vSprinter, sVidange1, mechanic,
                upcoming(upcomingSlots, 9), LocalTime.of(9, 0), AppointmentStatus.PENDING,
                null, "Vidange 15 000 km + inspection complète");
        saveAppointment(garage1, cMarie, vClio, sDiag1, mechanic1,
                upcoming(upcomingSlots, 10), LocalTime.of(11, 0), AppointmentStatus.PENDING,
                null, "Voyant ABS allumé après stationnement");
        saveAppointment(garage1, cJeanPaul, vC3, sClim1, mechanic1,
                upcoming(upcomingSlots, 11), LocalTime.of(8, 0), AppointmentStatus.CONFIRMED,
                null, "Recharge clim avant l'été");

        // Garage 2 — semaine suivante
        saveAppointment(garage2, cCamille, vYaris, sEchap2, mechanic2,
                upcoming(upcomingSlots, 9), LocalTime.of(9, 0), AppointmentStatus.PENDING,
                null, "Bruit sourd sous le véhicule en décélération");
        saveAppointment(garage2, cEntreprise2, vPartner, sFreins2, mechanic2,
                upcoming(upcomingSlots, 10), LocalTime.of(14, 0), AppointmentStatus.CONFIRMED,
                null, "Freinage long distance, pièces commandées");
        saveAppointment(garage2, cNicolas, vA3, sSusp2, mechanic2,
                upcoming(upcomingSlots, 11), LocalTime.of(9, 30), AppointmentStatus.PENDING,
                null, "Caisse qui penche côté droit en virage");

        log.info("  Rendez-vous créés : 9 pour garage 1, 3 pour garage 2 + 8 RDV futurs enrichis");

        // ── Ordres de réparation Garage 1 ────────────────────────
        // OR terminé → facturé
        RepairOrder ro1 = RepairOrder.builder()
                .orderNumber("OR-" + today.minusDays(10).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0001").status(RepairOrderStatus.INVOICED)
                .description("Vidange complète + remplacement filtre à huile et filtre à air")
                .notes("Huile 5W30 Castrol Edge")
                .laborHours(new BigDecimal("1.00")).hourlyRate(new BigDecimal("55.00"))
                .totalParts(new BigDecimal("42.50")).totalLabor(new BigDecimal("55.00"))
                .totalAmount(new BigDecimal("97.50"))
                .garage(garage1).client(cMarie).vehicle(vClio).mechanic(mechanic1).appointment(apt1)
                .build();
        ro1 = repairOrderRepository.save(ro1);
        saveRepairOrderLine(ro1, "Huile moteur 5W30 5L", 1, "28.50", "PART");
        saveRepairOrderLine(ro1, "Filtre à huile", 1, "8.90", "PART");
        saveRepairOrderLine(ro1, "Filtre à air", 1, "5.10", "PART");
        saveRepairOrderLine(ro1, "Main d'oeuvre vidange", 1, "55.00", "LABOR");

        // OR en cours
        RepairOrder ro2 = RepairOrder.builder()
                .orderNumber("OR-" + today.minusDays(7).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0002").status(RepairOrderStatus.IN_PROGRESS)
                .description("Remplacement plaquettes de frein avant + contrôle disques")
                .laborHours(new BigDecimal("1.50")).hourlyRate(new BigDecimal("55.00"))
                .totalParts(new BigDecimal("67.80")).totalLabor(new BigDecimal("82.50"))
                .totalAmount(new BigDecimal("150.30"))
                .garage(garage1).client(cJeanPaul).vehicle(vC3).mechanic(mechanic1).appointment(apt2)
                .build();
        ro2 = repairOrderRepository.save(ro2);
        saveRepairOrderLine(ro2, "Jeu plaquettes frein AV", 1, "45.90", "PART");
        saveRepairOrderLine(ro2, "Capteur d'usure", 2, "10.95", "PART");
        saveRepairOrderLine(ro2, "Main d'oeuvre freins", 1, "82.50", "LABOR");

        // OR en attente de pièces
        RepairOrder ro3 = RepairOrder.builder()
                .orderNumber("OR-" + today.minusDays(3).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0003").status(RepairOrderStatus.WAITING_PARTS)
                .description("Remplacement kit distribution + pompe à eau")
                .notes("Courroie Gates K015603XS commandée - livraison prévue J+2")
                .laborHours(new BigDecimal("4.00")).hourlyRate(new BigDecimal("55.00"))
                .totalParts(new BigDecimal("285.00")).totalLabor(new BigDecimal("220.00"))
                .totalAmount(new BigDecimal("505.00"))
                .garage(garage1).client(cSophie).vehicle(vBMW).mechanic(mechanic1)
                .build();
        ro3 = repairOrderRepository.save(ro3);
        saveRepairOrderLine(ro3, "Kit distribution Gates", 1, "189.00", "PART");
        saveRepairOrderLine(ro3, "Pompe à eau", 1, "78.00", "PART");
        saveRepairOrderLine(ro3, "Liquide de refroidissement 5L", 1, "18.00", "PART");
        saveRepairOrderLine(ro3, "Main d'oeuvre distribution", 1, "220.00", "LABOR");

        // OR brouillon
        RepairOrder ro4 = RepairOrder.builder()
                .orderNumber("OR-" + yyyyMMdd + "-0004").status(RepairOrderStatus.DRAFT)
                .description("Diagnostic voyant moteur - à compléter après diagnostic")
                .garage(garage1).client(cMarie).vehicle(v208).mechanic(mechanic1).appointment(apt5)
                .build();
        repairOrderRepository.save(ro4);

        // ── OR Garage 2 ─────────────────────────────────────────
        RepairOrder ro5 = RepairOrder.builder()
                .orderNumber("OR-" + today.minusDays(5).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0005").status(RepairOrderStatus.COMPLETED)
                .description("Vidange + contrôle niveaux")
                .laborHours(new BigDecimal("0.50")).hourlyRate(new BigDecimal("60.00"))
                .totalParts(new BigDecimal("35.90")).totalLabor(new BigDecimal("30.00"))
                .totalAmount(new BigDecimal("65.90"))
                .garage(garage2).client(cIsabelle).vehicle(vGolf).mechanic(mechanic2).appointment(apt10)
                .build();
        ro5 = repairOrderRepository.save(ro5);
        saveRepairOrderLine(ro5, "Huile 0W20 4L", 1, "32.90", "PART");
        saveRepairOrderLine(ro5, "Filtre à huile", 1, "3.00", "PART");
        saveRepairOrderLine(ro5, "Main d'oeuvre", 1, "30.00", "LABOR");

        RepairOrder ro6 = RepairOrder.builder()
                .orderNumber("OR-" + yyyyMMdd + "-0006").status(RepairOrderStatus.PENDING)
                .description("Préparation remplacement embrayage Mini Cooper")
                .notes("Attente validation client + acompte")
                .laborHours(new BigDecimal("0.00")).hourlyRate(new BigDecimal("60.00"))
                .totalParts(new BigDecimal("0.00")).totalLabor(new BigDecimal("0.00"))
                .totalAmount(new BigDecimal("0.00"))
                .garage(garage2).client(cYanis).vehicle(vMini).mechanic(mechanic2)
                .build();
        repairOrderRepository.save(ro6);

        RepairOrder ro7 = RepairOrder.builder()
                .orderNumber("OR-" + today.minusDays(2).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0007").status(RepairOrderStatus.CANCELLED)
                .description("Carrosserie utilitaire - intervention annulée")
                .notes("Client indisponible sur la période")
                .garage(garage2).client(cEntreprise2).vehicle(vPartner).mechanic(mechanic2)
                .build();
        repairOrderRepository.save(ro7);

        log.info("  Ordres de réparation créés : 4 pour garage 1, 1 pour garage 2");

        // ── Devis Garage 1 ───────────────────────────────────────
        Quote q1 = Quote.builder()
                .quoteNumber("DEV-" + today.minusDays(20).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0001").status(QuoteStatus.ACCEPTED)
                .validUntil(LocalDate.now().plusDays(15))
                .totalHt(new BigDecimal("421.67")).totalTva(new BigDecimal("84.33"))
                .totalTtc(new BigDecimal("506.00"))
                .notes("Devis accepté le 25/01, intervention planifiée")
                .garage(garage1).client(cSophie).vehicle(vBMW)
                .build();
        q1 = quoteRepository.save(q1);
        saveQuoteLine(q1, "Kit distribution Gates", 1, "189.00", "20.00");
        saveQuoteLine(q1, "Pompe à eau", 1, "78.00", "20.00");
        saveQuoteLine(q1, "Liquide de refroidissement 5L", 1, "18.00", "20.00");
        saveQuoteLine(q1, "Main d'oeuvre (4h)", 1, "220.00", "20.00");

        Quote q2 = Quote.builder()
                .quoteNumber("DEV-" + today.minusDays(7).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0002").status(QuoteStatus.SENT)
                .validUntil(LocalDate.now().plusDays(30))
                .totalHt(new BigDecimal("583.33")).totalTva(new BigDecimal("116.67"))
                .totalTtc(new BigDecimal("700.00"))
                .notes("Devis envoyé par email le 03/02")
                .garage(garage1).client(cThomas).vehicle(vMegane)
                .build();
        q2 = quoteRepository.save(q2);
        saveQuoteLine(q2, "Embrayage complet (kit)", 1, "320.00", "20.00");
        saveQuoteLine(q2, "Volant moteur bimasse", 1, "180.00", "20.00");
        saveQuoteLine(q2, "Main d'oeuvre (5h)", 1, "275.00", "20.00");

        Quote q3 = Quote.builder()
                .quoteNumber("DEV-" + today.minusDays(3).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0003").status(QuoteStatus.DRAFT)
                .validUntil(LocalDate.now().plusDays(30))
                .totalHt(new BigDecimal("95.83")).totalTva(new BigDecimal("19.17"))
                .totalTtc(new BigDecimal("115.00"))
                .garage(garage1).client(cJeanPaul).vehicle(vC3)
                .build();
        q3 = quoteRepository.save(q3);
        saveQuoteLine(q3, "Recharge gaz clim R1234yf", 1, "60.00", "20.00");
        saveQuoteLine(q3, "Contrôle étanchéité circuit", 1, "35.00", "10.00");

        // ── Devis Garage 2 ───────────────────────────────────────
        Quote q4 = Quote.builder()
                .quoteNumber("DEV-" + today.minusDays(14).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0004").status(QuoteStatus.REFUSED)
                .validUntil(LocalDate.now().minusDays(5))
                .totalHt(new BigDecimal("704.17")).totalTva(new BigDecimal("140.83"))
                .totalTtc(new BigDecimal("845.00"))
                .notes("Client a trouvé moins cher ailleurs")
                .garage(garage2).client(cNicolas).vehicle(vA3)
                .build();
        q4 = quoteRepository.save(q4);
        saveQuoteLine(q4, "Kit embrayage complet Sachs", 1, "380.00", "20.00");
        saveQuoteLine(q4, "Volant moteur LUK", 1, "220.00", "20.00");
        saveQuoteLine(q4, "Main d'oeuvre (5h)", 1, "300.00", "20.00");

        Quote q5 = Quote.builder()
                .quoteNumber("DEV-" + today.minusDays(40).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0005").status(QuoteStatus.EXPIRED)
                .validUntil(LocalDate.now().minusDays(20))
                .totalHt(new BigDecimal("140.83")).totalTva(new BigDecimal("28.17"))
                .totalTtc(new BigDecimal("169.00"))
                .notes("Devis expiré sans retour client")
                .garage(garage2).client(cYanis).vehicle(vMini)
                .build();
        q5 = quoteRepository.save(q5);
        saveQuoteLine(q5, "Révision intermédiaire", 1, "69.00", "20.00");
        saveQuoteLine(q5, "Remplacement bougies", 1, "100.00", "20.00");

        log.info("  Devis créés : 3 pour garage 1, 1 pour garage 2");

        // ── Factures Garage 1 ────────────────────────────────────
        Invoice inv1 = Invoice.builder()
                .invoiceNumber("FA-" + today.minusDays(10).format(DateTimeFormatter.ofPattern("yyyyMM")) + "-0001").status(InvoiceStatus.PAID)
                .issueDate(LocalDate.now().minusDays(10))
                .dueDate(LocalDate.now().minusDays(10).plusDays(30))
                .totalHt(new BigDecimal("81.25")).totalTva(new BigDecimal("16.25"))
                .totalTtc(new BigDecimal("97.50"))
                .notes("Payée par CB le jour même")
                .garage(garage1).client(cMarie).repairOrder(ro1)
                .build();
        inv1 = invoiceRepository.save(inv1);
        saveInvoiceLine(inv1, "Huile 5W30 + filtres", 1, "42.50", "20.00");
        saveInvoiceLine(inv1, "Main d'oeuvre vidange (1h)", 1, "55.00", "20.00");

        Invoice inv2 = Invoice.builder()
                .invoiceNumber("FA-" + today.minusDays(2).format(DateTimeFormatter.ofPattern("yyyyMM")) + "-0002").status(InvoiceStatus.ISSUED)
                .issueDate(LocalDate.now().minusDays(2))
                .dueDate(LocalDate.now().plusDays(28))
                .totalHt(new BigDecimal("125.25")).totalTva(new BigDecimal("25.05"))
                .totalTtc(new BigDecimal("150.30"))
                .garage(garage1).client(cJeanPaul).repairOrder(ro2)
                .build();
        inv2 = invoiceRepository.save(inv2);
        saveInvoiceLine(inv2, "Plaquettes + capteurs", 1, "67.80", "20.00");
        saveInvoiceLine(inv2, "Main d'oeuvre freins (1.5h)", 1, "82.50", "20.00");

        Invoice inv3 = Invoice.builder()
                .invoiceNumber("FA-" + today.minusDays(45).format(DateTimeFormatter.ofPattern("yyyyMM")) + "-0003").status(InvoiceStatus.OVERDUE)
                .issueDate(LocalDate.now().minusDays(45))
                .dueDate(LocalDate.now().minusDays(15))
                .totalHt(new BigDecimal("66.58")).totalTva(new BigDecimal("13.32"))
                .totalTtc(new BigDecimal("79.90"))
                .notes("Relance envoyée le " + LocalDate.now().minusDays(5))
                .garage(garage1).client(cSophie)
                .build();
        inv3 = invoiceRepository.save(inv3);
        saveInvoiceLine(inv3, "Contrôle technique VL", 1, "79.90", "20.00");

        // ── Facture Garage 2 ─────────────────────────────────────
        Invoice inv4 = Invoice.builder()
                .invoiceNumber("FA-" + today.minusDays(5).format(DateTimeFormatter.ofPattern("yyyyMM")) + "-0004").status(InvoiceStatus.PAID)
                .issueDate(LocalDate.now().minusDays(5))
                .dueDate(LocalDate.now().plusDays(25))
                .totalHt(new BigDecimal("54.92")).totalTva(new BigDecimal("10.98"))
                .totalTtc(new BigDecimal("65.90"))
                .notes("Payée par virement")
                .garage(garage2).client(cIsabelle).repairOrder(ro5)
                .build();
        inv4 = invoiceRepository.save(inv4);
        saveInvoiceLine(inv4, "Huile + filtre", 1, "35.90", "20.00");
        saveInvoiceLine(inv4, "Main d'oeuvre (0.5h)", 1, "30.00", "20.00");

        Invoice inv5 = Invoice.builder()
                .invoiceNumber("FA-" + yyyyMM + "-0005").status(InvoiceStatus.DRAFT)
                .issueDate(LocalDate.now())
                .dueDate(LocalDate.now().plusDays(30))
                .totalHt(new BigDecimal("320.83")).totalTva(new BigDecimal("64.17"))
                .totalTtc(new BigDecimal("385.00"))
                .notes("Brouillon avant envoi au client flotte")
                .garage(garage1).client(cEntreprise)
                .build();
        inv5 = invoiceRepository.save(inv5);
        saveInvoiceLine(inv5, "Préparation intervention flotte", 1, "185.00", "20.00");
        saveInvoiceLine(inv5, "Pièces de freinage", 1, "200.00", "20.00");

        Invoice inv6 = Invoice.builder()
                .invoiceNumber("FA-" + today.minusDays(90).format(DateTimeFormatter.ofPattern("yyyyMM")) + "-0006").status(InvoiceStatus.CANCELLED)
                .issueDate(LocalDate.now().minusDays(90))
                .dueDate(LocalDate.now().minusDays(60))
                .totalHt(new BigDecimal("191.67")).totalTva(new BigDecimal("38.33"))
                .totalTtc(new BigDecimal("230.00"))
                .notes("Facture annulée suite à avoir")
                .garage(garage2).client(cYanis)
                .build();
        inv6 = invoiceRepository.save(inv6);
        saveInvoiceLine(inv6, "Intervention annulée", 1, "230.00", "10.00");

        log.info("  Factures créées : 3 pour garage 1, 2 pour garage 2 (base)");

        // ══════════════════════════════════════════════════════════
        // ── Nouveaux clients Garage 1 ────────────────────────────
        // ══════════════════════════════════════════════════════════
        Client cRomain = Client.builder()
                .firstName("Romain").lastName("Leroy")
                .email("romain.leroy@email.fr").phone("06 12 34 56 78")
                .addressLine1("9 Rue Garibaldi").zipCode("69006").city("Lyon")
                .notes("Nouveau client — recommandé par Jean-Paul Lefebvre").consentGiven(true).build();
        cRomain.getGarages().add(garage1);
        cRomain = clientRepository.save(cRomain);

        Client cEmma = Client.builder()
                .firstName("Emma").lastName("Verdier")
                .email("emma.verdier@email.fr").phone("06 23 45 67 89")
                .addressLine1("34 Cours Franklin Roosevelt").zipCode("69006").city("Lyon")
                .consentGiven(true).build();
        cEmma.getGarages().add(garage1);
        cEmma = clientRepository.save(cEmma);

        Client cMarc = Client.builder()
                .firstName("Marc").lastName("Tissot")
                .email("marc.tissot@email.fr").phone("06 34 56 78 90")
                .addressLine1("12 Allée des Cerisiers").zipCode("69300").city("Caluire-et-Cuire")
                .notes("Fait beaucoup de km, préfère les rendez-vous tôt le matin").consentGiven(true).build();
        cMarc.getGarages().add(garage1);
        cMarc = clientRepository.save(cMarc);

        Client cNathalie = Client.builder()
                .firstName("Nathalie").lastName("Bourgeois")
                .email("nathalie.bourgeois@email.fr").phone("06 45 67 89 01")
                .addressLine1("7 Rue Pierre Corneille").zipCode("69006").city("Lyon")
                .consentGiven(true).build();
        cNathalie.getGarages().add(garage1);
        cNathalie = clientRepository.save(cNathalie);

        // ── Nouveaux clients Garage 2 ────────────────────────────
        Client cAntoine = Client.builder()
                .firstName("Antoine").lastName("Boulanger")
                .email("antoine.boulanger@email.fr").phone("07 56 78 90 12")
                .addressLine1("18 Rue du Bac").zipCode("75007").city("Paris")
                .notes("Véhicule électrique — préférence interventions courtes").consentGiven(true).build();
        cAntoine.getGarages().add(garage2);
        cAntoine = clientRepository.save(cAntoine);

        Client cPriya = Client.builder()
                .firstName("Priya").lastName("Sharma")
                .email("priya.sharma@email.fr").phone("07 67 89 01 23")
                .addressLine1("52 Avenue de la Bourdonnais").zipCode("75007").city("Paris")
                .consentGiven(true).build();
        cPriya.getGarages().add(garage2);
        cPriya = clientRepository.save(cPriya);

        log.info("  +6 nouveaux clients (4 garage1, 2 garage2)");

        // ── Nouveaux véhicules ───────────────────────────────────
        Vehicle vPolo = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("GH-789-IJ").brand("Volkswagen").model("Polo VI")
                .year(2023).fuelType("Essence").mileage(12000)
                .nextMotDate(LocalDate.now().plusYears(3))
                .nextServiceDate(LocalDate.now().plusMonths(8))
                .client(cRomain).garage(garage1).build());

        Vehicle vIbiza = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("KL-012-MN").brand("Seat").model("Ibiza")
                .year(2021).fuelType("Essence").mileage(38500)
                .nextMotDate(LocalDate.now().plusMonths(10))
                .nextServiceDate(LocalDate.now().minusWeeks(3))
                .notes("Entretien en retard de 3 semaines")
                .client(cEmma).garage(garage1).build());

        Vehicle vDuster = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("OP-345-QR").brand("Dacia").model("Duster")
                .year(2020).fuelType("Diesel").mileage(87000)
                .nextMotDate(LocalDate.now().plusMonths(4))
                .nextServiceDate(LocalDate.now().plusWeeks(3))
                .client(cMarc).garage(garage1).build());

        Vehicle vSportage = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("ST-678-UV").brand("Kia").model("Sportage")
                .year(2022).fuelType("Hybride").mileage(24000)
                .nextMotDate(LocalDate.now().plusYears(2))
                .nextServiceDate(LocalDate.now().plusMonths(6))
                .client(cNathalie).garage(garage1).build());

        Vehicle vTesla = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("WX-901-YZ").brand("Tesla").model("Model 3")
                .year(2023).fuelType("Électrique").mileage(18000)
                .nextMotDate(LocalDate.now().plusYears(2))
                .notes("Véhicule électrique — pas de vidange moteur")
                .client(cAntoine).garage(garage2).build());

        Vehicle vCivic = vehicleRepository.save(Vehicle.builder()
                .registrationNumber("AB-234-CD").brand("Honda").model("Civic e:HEV")
                .year(2021).fuelType("Hybride").mileage(45000)
                .nextMotDate(LocalDate.now().plusMonths(7))
                .nextServiceDate(LocalDate.now().plusMonths(2))
                .client(cPriya).garage(garage2).build());

        log.info("  +6 nouveaux véhicules");

        // ── Nouveaux RDV — historique 3 mois ────────────────────
        Appointment aptH1 = saveAppointment(garage1, cLaura, vFiesta, sDiag1, mechanic,
                today.minusDays(45), LocalTime.of(8, 30), AppointmentStatus.COMPLETED,
                "Diagnostic complet — alternateur HS, batterie à remplacer", "Voyant batterie intermittent");

        Appointment aptH2 = saveAppointment(garage1, cEntreprise, vSprinter, sVidange1, mechanic,
                today.minusDays(38), LocalTime.of(9, 0), AppointmentStatus.COMPLETED,
                "Révision 15 000 km effectuée — RAS", "Révision périodique flotte");

        saveAppointment(garage1, cRomain, vPolo, sVidange1, mechanic1,
                today.minusDays(30), LocalTime.of(10, 0), AppointmentStatus.COMPLETED,
                "Premier entretien effectué, RAS", "Première vidange après 12 000 km");

        saveAppointment(garage1, cMarc, vDuster, sFreins1, mechanic1,
                today.minusDays(25), LocalTime.of(8, 0), AppointmentStatus.COMPLETED,
                "Plaquettes + disques avant remplacés", "Grincement au freinage");

        saveAppointment(garage2, cNicolas, vA3, sEchap2, mechanic2,
                today.minusDays(20), LocalTime.of(14, 0), AppointmentStatus.COMPLETED,
                "Silencieux arrière remplacé", "Bruit d'échappement en décélération");

        saveAppointment(garage2, cCamille, vYaris, sDiag1, mechanic2,
                today.minusDays(18), LocalTime.of(11, 0), AppointmentStatus.COMPLETED,
                "Défaut capteur O2 détecté et remplacé", "Voyant moteur allumé");

        saveAppointment(garage1, cNathalie, vSportage, sCT1, mechanic1,
                today.minusDays(15), LocalTime.of(9, 30), AppointmentStatus.COMPLETED,
                "CT OK sans observations", null);

        saveAppointment(garage2, cPriya, vCivic, sFreins2, mechanic2,
                today.minusDays(12), LocalTime.of(10, 0), AppointmentStatus.COMPLETED,
                "Freins avant + arrière remplacés", "Freinage pas efficace");

        Appointment aptH9 = saveAppointment(garage1, cEmma, vIbiza, sDistrib1, mechanic,
                today.minusDays(8), LocalTime.of(8, 0), AppointmentStatus.COMPLETED,
                "Kit distribution remplacé — courroie + galets + pompe", "Kilométrage élevé, prévention");

        // RDV futurs supplémentaires
        saveAppointment(garage1, cRomain, vPolo, sPneus1, mechanic1,
                upcoming(upcomingSlots, 12), LocalTime.of(14, 0), AppointmentStatus.CONFIRMED,
                null, "Passage pneus été");

        saveAppointment(garage1, cMarc, vDuster, sDiag1, mechanic,
                upcoming(upcomingSlots, 13), LocalTime.of(8, 30), AppointmentStatus.PENDING,
                null, "Voyant TPMS allumé depuis 1 semaine");

        saveAppointment(garage1, cNathalie, vSportage, sClim1, mechanic1,
                upcoming(upcomingSlots, 14), LocalTime.of(10, 0), AppointmentStatus.CONFIRMED,
                null, "Clim insuffisante, recharge demandée");

        saveAppointment(garage2, cAntoine, vTesla, sDiag1, mechanic2,
                upcoming(upcomingSlots, 15), LocalTime.of(9, 0), AppointmentStatus.PENDING,
                null, "Alerte système freinage régénératif");

        saveAppointment(garage2, cPriya, vCivic, sVidange2, mechanic2,
                upcoming(upcomingSlots, 16), LocalTime.of(14, 30), AppointmentStatus.PENDING,
                null, null);

        saveAppointment(garage1, cSophie, vBMW, sVidange1, mechanic1,
                upcoming(upcomingSlots, 17), LocalTime.of(8, 0), AppointmentStatus.PENDING,
                null, "Vidange prévue après la distribution");

        saveAppointment(garage2, cIsabelle, vGolf, sCT1, mechanic2,
                upcoming(upcomingSlots, 18), LocalTime.of(11, 0), AppointmentStatus.CONFIRMED,
                null, "CT obligatoire");

        log.info("  +16 RDV (historique 3 mois + planning 3 semaines)");

        // ── Nouveaux OR ──────────────────────────────────────────
        // OR complété — batterie + alternateur (lié à aptH1 et inv7)
        RepairOrder ro8 = RepairOrder.builder()
                .orderNumber("OR-" + today.minusDays(45).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0008")
                .status(RepairOrderStatus.INVOICED)
                .description("Remplacement batterie 70Ah + alternateur défectueux")
                .notes("Alternateur testé hors tension avant remplacement")
                .laborHours(new BigDecimal("2.50")).hourlyRate(new BigDecimal("55.00"))
                .totalParts(new BigDecimal("248.00")).totalLabor(new BigDecimal("137.50"))
                .totalAmount(new BigDecimal("385.50"))
                .garage(garage1).client(cLaura).vehicle(vFiesta).mechanic(mechanic).appointment(aptH1)
                .build();
        ro8 = repairOrderRepository.save(ro8);
        saveRepairOrderLine(ro8, "Batterie 70Ah Varta", 1, "98.00", "PART");
        saveRepairOrderLine(ro8, "Alternateur reconditionné", 1, "150.00", "PART");
        saveRepairOrderLine(ro8, "Main d'oeuvre (2.5h)", 1, "137.50", "LABOR");

        // OR complété — révision Sprinter flotte (lié à aptH2 et inv9)
        RepairOrder ro9 = RepairOrder.builder()
                .orderNumber("OR-" + today.minusDays(38).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0009")
                .status(RepairOrderStatus.INVOICED)
                .description("Révision 15 000 km + contrôle général + filtres")
                .notes("Véhicule flotte — bon état général")
                .laborHours(new BigDecimal("2.00")).hourlyRate(new BigDecimal("55.00"))
                .totalParts(new BigDecimal("78.50")).totalLabor(new BigDecimal("110.00"))
                .totalAmount(new BigDecimal("188.50"))
                .garage(garage1).client(cEntreprise).vehicle(vSprinter).mechanic(mechanic).appointment(aptH2)
                .build();
        ro9 = repairOrderRepository.save(ro9);
        saveRepairOrderLine(ro9, "Huile Diesel 5W30 7L", 1, "42.00", "PART");
        saveRepairOrderLine(ro9, "Filtre à huile", 1, "12.50", "PART");
        saveRepairOrderLine(ro9, "Filtre à air", 1, "14.00", "PART");
        saveRepairOrderLine(ro9, "Filtre à carburant", 1, "10.00", "PART");
        saveRepairOrderLine(ro9, "Main d'oeuvre révision (2h)", 1, "110.00", "LABOR");

        // OR en cours — distribution Ibiza (lié à aptH9)
        RepairOrder ro10 = RepairOrder.builder()
                .orderNumber("OR-" + today.minusDays(8).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0010")
                .status(RepairOrderStatus.IN_PROGRESS)
                .description("Remplacement kit distribution + galets + pompe à eau")
                .notes("En attente validation couple de serrage avant test démarrage")
                .laborHours(new BigDecimal("4.00")).hourlyRate(new BigDecimal("55.00"))
                .totalParts(new BigDecimal("312.00")).totalLabor(new BigDecimal("220.00"))
                .totalAmount(new BigDecimal("532.00"))
                .garage(garage1).client(cEmma).vehicle(vIbiza).mechanic(mechanic).appointment(aptH9)
                .build();
        ro10 = repairOrderRepository.save(ro10);
        saveRepairOrderLine(ro10, "Kit distribution complet", 1, "215.00", "PART");
        saveRepairOrderLine(ro10, "Pompe à eau", 1, "79.00", "PART");
        saveRepairOrderLine(ro10, "Joint de culasse (préventif)", 1, "18.00", "PART");
        saveRepairOrderLine(ro10, "Main d'oeuvre distribution (4h)", 1, "220.00", "LABOR");

        // OR ouvert — freins A3 garage2
        RepairOrder ro11 = RepairOrder.builder()
                .orderNumber("OR-" + yyyyMMdd + "-0011")
                .status(RepairOrderStatus.DRAFT)
                .description("Remplacement freins complets avant — plaquettes + disques")
                .garage(garage2).client(cNicolas).vehicle(vA3).mechanic(mechanic2)
                .build();
        repairOrderRepository.save(ro11);

        log.info("  +4 OR (INVOICED x2, IN_PROGRESS, DRAFT)");

        // ── Nouveaux Devis ───────────────────────────────────────
        // Devis brouillon — révision Polo
        Quote q6 = Quote.builder()
                .quoteNumber("DEV-" + today.minusDays(2).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0006")
                .status(QuoteStatus.DRAFT)
                .validUntil(LocalDate.now().plusDays(30))
                .totalHt(new BigDecimal("116.58")).totalTva(new BigDecimal("23.32"))
                .totalTtc(new BigDecimal("139.90"))
                .garage(garage1).client(cRomain).vehicle(vPolo)
                .build();
        q6 = quoteRepository.save(q6);
        saveQuoteLine(q6, "Vidange + filtre à huile", 1, "49.90", "20.00");
        saveQuoteLine(q6, "Filtre à air", 1, "14.90", "20.00");
        saveQuoteLine(q6, "Main d'oeuvre (1h)", 1, "55.00", "20.00");

        // Devis envoyé — embrayage Ibiza
        Quote q7 = Quote.builder()
                .quoteNumber("DEV-" + today.minusDays(4).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0007")
                .status(QuoteStatus.SENT)
                .validUntil(LocalDate.now().plusDays(26))
                .totalHt(new BigDecimal("645.83")).totalTva(new BigDecimal("129.17"))
                .totalTtc(new BigDecimal("775.00"))
                .notes("Envoyé par email le " + today.minusDays(4))
                .garage(garage1).client(cEmma).vehicle(vIbiza)
                .build();
        q7 = quoteRepository.save(q7);
        saveQuoteLine(q7, "Kit embrayage Valeo", 1, "345.00", "20.00");
        saveQuoteLine(q7, "Volant moteur bimasse", 1, "165.00", "20.00");
        saveQuoteLine(q7, "Main d'oeuvre embrayage (5h)", 1, "275.00", "20.00");

        // Devis accepté — pneumatiques Duster
        Quote q8 = Quote.builder()
                .quoteNumber("DEV-" + today.minusDays(10).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0008")
                .status(QuoteStatus.ACCEPTED)
                .validUntil(LocalDate.now().plusDays(20))
                .totalHt(new BigDecimal("291.67")).totalTva(new BigDecimal("58.33"))
                .totalTtc(new BigDecimal("350.00"))
                .notes("Accepté par email — pneus 4 saisons")
                .garage(garage1).client(cMarc).vehicle(vDuster)
                .build();
        q8 = quoteRepository.save(q8);
        saveQuoteLine(q8, "Pneus 215/65 R16 4 saisons (x4)", 4, "68.00", "20.00");
        saveQuoteLine(q8, "Montage + équilibrage (x4)", 1, "20.00", "20.00");

        // Devis expiré — révision Sportage
        Quote q9 = Quote.builder()
                .quoteNumber("DEV-" + today.minusDays(55).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0009")
                .status(QuoteStatus.EXPIRED)
                .validUntil(LocalDate.now().minusDays(25))
                .totalHt(new BigDecimal("124.17")).totalTva(new BigDecimal("24.83"))
                .totalTtc(new BigDecimal("149.00"))
                .notes("Sans retour client — à relancer")
                .garage(garage1).client(cNathalie).vehicle(vSportage)
                .build();
        q9 = quoteRepository.save(q9);
        saveQuoteLine(q9, "Révision annuelle hybride", 1, "89.00", "20.00");
        saveQuoteLine(q9, "Contrôle climatisation", 1, "35.00", "20.00");

        // Devis brouillon — Tesla diagnostic
        Quote q10 = Quote.builder()
                .quoteNumber("DEV-" + today.minusDays(1).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0010")
                .status(QuoteStatus.DRAFT)
                .validUntil(LocalDate.now().plusDays(30))
                .totalHt(new BigDecimal("66.58")).totalTva(new BigDecimal("13.32"))
                .totalTtc(new BigDecimal("79.90"))
                .garage(garage2).client(cAntoine).vehicle(vTesla)
                .build();
        q10 = quoteRepository.save(q10);
        saveQuoteLine(q10, "Diagnostic électronique Tesla", 1, "49.00", "20.00");
        saveQuoteLine(q10, "Rapport d'inspection", 1, "39.00", "10.00");

        // Devis envoyé — freins + pneus Civic
        Quote q11 = Quote.builder()
                .quoteNumber("DEV-" + today.minusDays(6).format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-0011")
                .status(QuoteStatus.SENT)
                .validUntil(LocalDate.now().plusDays(24))
                .totalHt(new BigDecimal("408.33")).totalTva(new BigDecimal("81.67"))
                .totalTtc(new BigDecimal("490.00"))
                .notes("Envoyé avec PDF par email")
                .garage(garage2).client(cPriya).vehicle(vCivic)
                .build();
        q11 = quoteRepository.save(q11);
        saveQuoteLine(q11, "Freins complets AV + AR", 1, "289.00", "20.00");
        saveQuoteLine(q11, "Pneus 205/55 R16 (x2)", 2, "65.00", "20.00");
        saveQuoteLine(q11, "Main d'oeuvre (1.5h)", 1, "82.50", "20.00");

        log.info("  +6 devis (DRAFT x2, SENT x2, ACCEPTED, EXPIRED)");

        // ── Nouvelles Factures ───────────────────────────────────
        // Facture payée — batterie + alternateur Fiesta (liée ro8)
        Invoice inv7 = Invoice.builder()
                .invoiceNumber("FA-" + today.minusDays(44).format(DateTimeFormatter.ofPattern("yyyyMM")) + "-0007")
                .status(InvoiceStatus.PAID)
                .issueDate(LocalDate.now().minusDays(44))
                .dueDate(LocalDate.now().minusDays(14))
                .paymentDate(LocalDate.now().minusDays(44))
                .paymentMethod(PaymentMethod.CB)
                .totalHt(new BigDecimal("321.25")).totalTva(new BigDecimal("64.25"))
                .totalTtc(new BigDecimal("385.50"))
                .notes("Payée par CB le jour de la livraison")
                .garage(garage1).client(cLaura).repairOrder(ro8)
                .build();
        inv7 = invoiceRepository.save(inv7);
        saveInvoiceLine(inv7, "Batterie + alternateur", 1, "248.00", "20.00");
        saveInvoiceLine(inv7, "Main d'oeuvre (2.5h)", 1, "137.50", "20.00");

        // Facture payée — révision Sprinter flotte (liée ro9)
        Invoice inv8 = Invoice.builder()
                .invoiceNumber("FA-" + today.minusDays(37).format(DateTimeFormatter.ofPattern("yyyyMM")) + "-0008")
                .status(InvoiceStatus.PAID)
                .issueDate(LocalDate.now().minusDays(37))
                .dueDate(LocalDate.now().minusDays(7))
                .paymentDate(LocalDate.now().minusDays(30))
                .paymentMethod(PaymentMethod.VIREMENT)
                .totalHt(new BigDecimal("157.08")).totalTva(new BigDecimal("31.42"))
                .totalTtc(new BigDecimal("188.50"))
                .notes("Payée par virement — compte flotte Monfort Logistique")
                .garage(garage1).client(cEntreprise).repairOrder(ro9)
                .build();
        inv8 = invoiceRepository.save(inv8);
        saveInvoiceLine(inv8, "Filtres + huile Diesel 7L", 1, "78.50", "20.00");
        saveInvoiceLine(inv8, "Main d'oeuvre révision (2h)", 1, "110.00", "20.00");

        // Facture émise — freins Civic garage2
        Invoice inv9 = Invoice.builder()
                .invoiceNumber("FA-" + today.minusDays(11).format(DateTimeFormatter.ofPattern("yyyyMM")) + "-0009")
                .status(InvoiceStatus.ISSUED)
                .issueDate(LocalDate.now().minusDays(11))
                .dueDate(LocalDate.now().plusDays(19))
                .totalHt(new BigDecimal("348.33")).totalTva(new BigDecimal("69.67"))
                .totalTtc(new BigDecimal("418.00"))
                .garage(garage2).client(cPriya)
                .build();
        inv9 = invoiceRepository.save(inv9);
        saveInvoiceLine(inv9, "Freins complets AV + AR", 1, "289.00", "20.00");
        saveInvoiceLine(inv9, "Main d'oeuvre freins (1.5h)", 1, "90.00", "20.00");

        // Facture en retard — échappement A3 garage2
        Invoice inv10 = Invoice.builder()
                .invoiceNumber("FA-" + today.minusDays(52).format(DateTimeFormatter.ofPattern("yyyyMM")) + "-0010")
                .status(InvoiceStatus.OVERDUE)
                .issueDate(LocalDate.now().minusDays(52))
                .dueDate(LocalDate.now().minusDays(22))
                .totalHt(new BigDecimal("215.83")).totalTva(new BigDecimal("43.17"))
                .totalTtc(new BigDecimal("259.00"))
                .notes("Relance envoyée le " + today.minusDays(10))
                .garage(garage2).client(cNicolas)
                .build();
        inv10 = invoiceRepository.save(inv10);
        saveInvoiceLine(inv10, "Silencieux arrière", 1, "145.00", "20.00");
        saveInvoiceLine(inv10, "Main d'oeuvre (1h)", 1, "65.00", "20.00");
        saveInvoiceLine(inv10, "Diagnostic préalable", 1, "49.00", "10.00");

        // Flush JPA context so garages and invoices are visible to jdbcTemplate (JDBC bypasses cache).
        entityManager.flush();

        // Initialize invoice_sequences from Java objects — avoids re-reading from DB.
        Map<String, Integer> seqMap = new HashMap<>();
        for (Invoice inv : java.util.Arrays.asList(inv1, inv2, inv3, inv4, inv5, inv6, inv7, inv8, inv9, inv10)) {
            String num = inv.getInvoiceNumber();
            if (num == null || num.length() < 14) continue;
            String prefix    = num.substring(0, 2);
            String yearMonth = num.substring(3, 9);
            int    seq       = Integer.parseInt(num.substring(10));
            String key = inv.getGarage().getId() + "|" + yearMonth + "|" + prefix;
            seqMap.merge(key, seq, Math::max);
        }
        for (Map.Entry<String, Integer> entry : seqMap.entrySet()) {
            String[] parts = entry.getKey().split("\\|");
            jdbcTemplate.update(
                "INSERT INTO invoice_sequences (garage_id, year_month, prefix, next_val) " +
                "VALUES (?::uuid, ?, ?, ?) " +
                "ON CONFLICT (garage_id, year_month, prefix) " +
                "DO UPDATE SET next_val = GREATEST(invoice_sequences.next_val, EXCLUDED.next_val)",
                parts[0], parts[1], parts[2], entry.getValue()
            );
        }

        log.info("  +4 factures (PAID x2, ISSUED, OVERDUE)");

        // ── Notifications ────────────────────────────────────────
        notificationRepository.save(Notification.builder()
                .type(NotificationType.APPOINTMENT_CONFIRMATION)
                .title("RDV confirmé").message("Votre rendez-vous du " + today + " à 09:00 pour Vidange + filtre est confirmé.")
                .read(false).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.APPOINTMENT_REMINDER)
                .title("Rappel RDV demain").message("Rappel : RDV demain à 09:00 pour " + cNicolas.getFirstName() + " " + cNicolas.getLastName() + " (Freins complets)")
                .read(false).garage(garage2).user(owner2).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.REPAIR_COMPLETED)
                .title("Réparation terminée").message("La vidange du véhicule AB-123-CD (Renault Clio V) est terminée.")
                .read(true).sentByEmail(true).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.QUOTE_SENT)
                .title("Devis envoyé").message("Le devis " + q2.getQuoteNumber() + " a été envoyé à Thomas Petit par email.")
                .read(true).sentByEmail(true).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.INVOICE_SENT)
                .title("Facture envoyée").message("La facture " + inv2.getInvoiceNumber() + " de 150,30€ TTC a été envoyée à Jean-Paul Lefebvre.")
                .read(false).sentByEmail(true).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.MOT_REMINDER)
                .title("CT à renouveler").message("Le véhicule MN-012-OP (BMW Série 3) de Sophie Moreau a un contrôle technique expiré.")
                .read(false).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.MAINTENANCE_REMINDER)
                .title("Entretien en retard").message("Le véhicule QR-345-ST (Renault Mégane IV) de Thomas Petit a une vidange en retard.")
                .read(false).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.APPOINTMENT_CANCELLED)
                .title("RDV annulé").message("Thomas Petit a annulé son RDV carrosserie du " + today.minusDays(1) + ".")
                .read(true).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.REPAIR_STARTED)
                .title("Réparation démarrée").message("L'ordre " + ro2.getOrderNumber() + " est passé en cours d'exécution.")
                .read(false).garage(garage1).user(owner1).build());

        // Notifications supplémentaires garage 1
        notificationRepository.save(Notification.builder()
                .type(NotificationType.QUOTE_ACCEPTED)
                .title("Devis accepté ✓").message("Marc Tissot a accepté le devis " + q8.getQuoteNumber() + " (350,00 € TTC) — pneus 4 saisons Duster.")
                .read(false).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.INVOICE_PAID)
                .title("Facture réglée").message("Laura Chevalier a réglé la facture " + inv7.getInvoiceNumber() + " de 385,50 € TTC par CB.")
                .read(true).sentByEmail(false).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.INVOICE_PAID)
                .title("Virement reçu — flotte Monfort").message("La facture " + inv8.getInvoiceNumber() + " de 188,50 € TTC a été réglée par virement.")
                .read(true).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.MAINTENANCE_REMINDER)
                .title("Entretien en retard").message("Emma Verdier — Seat Ibiza KL-012-MN : entretien dû depuis 3 semaines.")
                .read(false).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.APPOINTMENT_CONFIRMATION)
                .title("RDV confirmé").message("Romain Leroy a confirmé son RDV montage pneus pour le " + upcoming(upcomingSlots, 12) + " à 14:00.")
                .read(false).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.QUOTE_SENT)
                .title("Devis envoyé").message("Le devis " + q7.getQuoteNumber() + " (775,00 € TTC) a été envoyé à Emma Verdier par email.")
                .read(true).sentByEmail(true).garage(garage1).user(owner1).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.REPAIR_COMPLETED)
                .title("Distribution Ibiza terminée").message("L'OR " + ro10.getOrderNumber() + " (Kit distribution Seat Ibiza) est en attente de validation finale.")
                .read(false).garage(garage1).user(owner1).build());

        // Notifications supplémentaires garage 2
        notificationRepository.save(Notification.builder()
                .type(NotificationType.INVOICE_SENT)
                .title("Facture envoyée").message("La facture " + inv9.getInvoiceNumber() + " de 418,00 € TTC a été envoyée à Priya Sharma.")
                .read(false).sentByEmail(true).garage(garage2).user(owner2).build());

        notificationRepository.save(Notification.builder()
                .type(NotificationType.MOT_REMINDER)
                .title("CT à planifier").message("Isabelle Garcia — Volkswagen Golf WX UV-678-WX : contrôle technique à prévoir dans 20 jours.")
                .read(false).garage(garage2).user(owner2).build());

        log.info("  Notifications créées : 18");

        showcaseGarageSeeder.seed(encodedPassword);
        syncDocumentSequences();

        log.info("=== Données de démonstration insérées avec succès ===");
        if (isProd()) {
            // Emails seulement : le mot de passe de production ne doit jamais être journalisé.
            log.info("  Comptes ADMIN : admin@monpetitatelier.fr · admin@test.com");
        } else {
            log.info("  Connexion : admin@monpetitatelier.fr / {}", DEV_PASSWORD);
            log.info("  Connexion : pierre.martin@monpetitatelier.fr / {}", DEV_PASSWORD);
            log.info("  Connexion : francois.dupont@monpetitatelier.fr / {}", DEV_PASSWORD);
            log.info("  Démonstration : demo@monpetitatelier.fr / {}", DEV_PASSWORD);
        }
    }

    /**
     * Aligne les compteurs de numérotation sur les numéros posés par le seed.
     *
     * <p>Le seed écrit ses numéros en dur, sans passer par {@code invoice_sequences},
     * {@code quote_sequences} ni {@code repair_order_sequences}. Le premier document créé à la main
     * le même mois (factures) ou le même jour (devis, OR) repartait donc de 0001 et tombait sur un
     * numéro déjà pris : 409 en pleine démonstration. Chaque compteur reprend le plus grand numéro
     * existant pour sa période.
     */
    private void syncDocumentSequences() {
        java.util.regex.Pattern invoicePattern = java.util.regex.Pattern.compile("^(FA|AV)-(\\d{6})-(\\d+)$");
        Map<String, Integer> invoiceMax = new HashMap<>();
        jdbcTemplate.query("SELECT garage_id, invoice_number FROM invoices WHERE invoice_number IS NOT NULL", rs -> {
            java.util.regex.Matcher m = invoicePattern.matcher(rs.getString("invoice_number"));
            if (m.matches()) {
                invoiceMax.merge(rs.getString("garage_id") + "|" + m.group(2) + "|" + m.group(1),
                        Integer.parseInt(m.group(3)), Math::max);
            }
        });
        invoiceMax.forEach((key, max) -> {
            String[] k = key.split("\\|");
            jdbcTemplate.update("INSERT INTO invoice_sequences (garage_id, year_month, prefix, next_val) "
                            + "VALUES (?, ?, ?, ?) ON CONFLICT (garage_id, year_month, prefix) "
                            + "DO UPDATE SET next_val = GREATEST(invoice_sequences.next_val, EXCLUDED.next_val)",
                    java.util.UUID.fromString(k[0]), k[1], k[2], max);
        });

        syncDailySequence("quotes", "quote_number", "DEV", "quote_sequences");
        syncDailySequence("repair_orders", "order_number", "OR", "repair_order_sequences");
    }

    private void syncDailySequence(String table, String column, String prefix, String sequenceTable) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("^" + prefix + "-(\\d{8})-(\\d+)$");
        Map<String, Integer> max = new HashMap<>();
        jdbcTemplate.query("SELECT garage_id, " + column + " AS number FROM " + table
                + " WHERE " + column + " IS NOT NULL", rs -> {
            java.util.regex.Matcher m = pattern.matcher(rs.getString("number"));
            if (m.matches()) {
                max.merge(rs.getString("garage_id") + "|" + m.group(1), Integer.parseInt(m.group(2)), Math::max);
            }
        });
        max.forEach((key, value) -> {
            String[] k = key.split("\\|");
            jdbcTemplate.update("INSERT INTO " + sequenceTable + " (garage_id, date_key, next_val) VALUES (?, ?, ?) "
                            + "ON CONFLICT (garage_id, date_key) "
                            + "DO UPDATE SET next_val = GREATEST(" + sequenceTable + ".next_val, EXCLUDED.next_val)",
                    java.util.UUID.fromString(k[0]), k[1], value);
        });
    }

    // ── Helpers ──────────────────────────────────────────────────

    /** Renvoie un créneau à venir (semaine en cours / suivante), cyclique si l'index dépasse. */
    private LocalDate upcoming(List<LocalDate> slots, int index) {
        return slots.get(index % slots.size());
    }

    private GarageService saveService(Garage garage, String name, String description, int durationMinutes, String price) {
        return garageServiceRepository.save(GarageService.builder()
                .name(name).description(description)
                .durationMinutes(durationMinutes).estimatedPrice(new BigDecimal(price))
                .active(true).garage(garage).build());
    }

    private void saveCatalogItem(Garage garage, String name, String description, String priceHt,
                                 String tvaRate, String lineType, boolean active) {
        workshopCatalogItemRepository.save(WorkshopCatalogItem.builder()
                .garage(garage)
                .name(name)
                .description(description)
                .defaultPriceHt(new BigDecimal(priceHt))
                .tvaRate(new BigDecimal(tvaRate))
                .lineType(lineType)
                .active(active)
                .build());
    }

    private void saveAvailability(Garage garage, DayOfWeekFlag day, String start, String end,
                                   int slotMinutes, int maxConcurrent) {
        availabilityRepository.save(Availability.builder()
                .dayOfWeek(day)
                .startTime(LocalTime.parse(start))
                .endTime(LocalTime.parse(end))
                .slotDurationMinutes(slotMinutes)
                .maxConcurrentAppointments(maxConcurrent)
                .active(true).garage(garage).build());
    }

    private Appointment saveAppointment(Garage garage, Client client, Vehicle vehicle,
                                        GarageService service, User mechanic,
                                        LocalDate date, LocalTime time,
                                        AppointmentStatus status, String notes, String clientNotes) {
        return appointmentRepository.save(Appointment.builder()
                .startTime(LocalDateTime.of(date, time))
                .endTime(LocalDateTime.of(date, time).plusMinutes(service.getDurationMinutes()))
                .status(status).notes(notes).clientNotes(clientNotes)
                .garage(garage).client(client).vehicle(vehicle).service(service).mechanic(mechanic)
                .build());
    }

    private void saveRepairOrderLine(RepairOrder order, String desc, int qty, String unitPrice, String lineType) {
        BigDecimal fallbackTva = order.getGarage() != null && order.getGarage().getDefaultTvaRate() != null
                ? order.getGarage().getDefaultTvaRate()
                : new BigDecimal("20.00");
        saveRepairOrderLine(order, desc, qty, unitPrice, lineType, fallbackTva.toPlainString());
    }

    private void saveRepairOrderLine(RepairOrder order, String desc, int qty, String unitPrice, String lineType, String tvaRateValue) {
        BigDecimal up = new BigDecimal(unitPrice);
        BigDecimal tvaRate = new BigDecimal(tvaRateValue);
        BigDecimal totalHt = up.multiply(BigDecimal.valueOf(qty));
        BigDecimal totalTtc = totalHt.add(totalHt.multiply(tvaRate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));

        RepairOrderLine line = RepairOrderLine.builder()
                .description(desc)
                .quantity(qty)
                .unitPrice(up)
                .tvaRate(tvaRate)
                .totalHt(totalHt)
                .totalTtc(totalTtc)
                .totalPrice(totalTtc)
                .lineType(lineType)
                .repairOrder(order)
                .build();
        order.getLines().add(line);
        repairOrderRepository.save(order);
    }

    private void saveQuoteLine(Quote quote, String desc, int qty, String unitPriceHt, String tvaRate) {
        BigDecimal ht = new BigDecimal(unitPriceHt);
        BigDecimal tva = new BigDecimal(tvaRate);
        BigDecimal totalHt = ht.multiply(BigDecimal.valueOf(qty));
        BigDecimal totalTtc = totalHt.add(totalHt.multiply(tva).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
        String computedLineType = desc.toLowerCase().contains("main d'oeuvre") ? "LABOR" : "PART";
        QuoteLine line = QuoteLine.builder()
                .description(desc).quantity(qty).unitPriceHt(ht).tvaRate(tva)
                .totalHt(totalHt).totalTtc(totalTtc).lineType(computedLineType).quote(quote).build();
        quote.getLines().add(line);
        quoteRepository.save(quote);
    }

    private void saveInvoiceLine(Invoice invoice, String desc, int qty, String unitPriceHt, String tvaRate) {
        BigDecimal ht = new BigDecimal(unitPriceHt);
        BigDecimal tva = new BigDecimal(tvaRate);
        BigDecimal totalHt = ht.multiply(BigDecimal.valueOf(qty));
        BigDecimal totalTtc = totalHt.add(totalHt.multiply(tva).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
        InvoiceLine line = InvoiceLine.builder()
                .description(desc).quantity(qty).unitPriceHt(ht).tvaRate(tva)
                .totalHt(totalHt).totalTtc(totalTtc).invoice(invoice).build();
        invoice.getLines().add(line);
        invoiceRepository.save(invoice);
    }
}
