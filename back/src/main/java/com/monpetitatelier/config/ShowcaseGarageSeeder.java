package com.monpetitatelier.config;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.FacadeBuilding;
import com.monpetitatelier.entity.enums.FacadeSign;
import com.monpetitatelier.entity.enums.*;
import com.monpetitatelier.repository.*;
import com.monpetitatelier.service.GarageModuleService;
import com.monpetitatelier.util.MoneyMath;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ateliers de démonstration pensés pour présenter l'outil : « Garage des Tilleuls » à un
 * garagiste, « Atelier Rayon Vert » ({@link Identity#bikeShowcase()}) à un atelier vélo.
 *
 * <p>Les trois ateliers historiques du {@link DataSeeder} servent aux tests et aux captures ; ils
 * ont grandi par ajouts successifs. Celui-ci raconte une journée cohérente : chaque client a une
 * histoire, chaque montant est calculé depuis ses lignes, chaque facture payée a ses règlements,
 * et chaque signal de la carte « À traiter aujourd'hui » a une cause visible. Toutes les dates
 * sont relatives au jour du chargement : le jeu reste vrai quel que soit le jour de la démo.
 *
 * <p>Comptes (mot de passe du seed, {@code Test1234!} hors production) :
 * <ul>
 *   <li>{@code demo@monpetitatelier.fr} — gérant, Julien Lemoine</li>
 *   <li>{@code demo.meca@monpetitatelier.fr} — mécanicien, Karim Haddad</li>
 *   <li>{@code camille.durand@example.com} — cliente avec espace client</li>
 *   <li>{@code demo.velo@monpetitatelier.fr} — gérante de l'atelier vélo, Élodie Garnier</li>
 *   <li>{@code demo.velo.meca@monpetitatelier.fr} — mécanicien cycles, Hugo Perrin</li>
 *   <li>{@code lea.martin@example.com} — cliente de l'atelier vélo avec espace client</li>
 * </ul>
 *
 * <p>Les adresses des clients sont en {@code example.com} (domaine réservé, RFC 2606) et les
 * numéros de téléphone dans les plages fictives de l'ARCEP : une relance automatique partie par
 * erreur depuis une instance de démonstration n'atteint personne.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShowcaseGarageSeeder {

    /**
     * Ce qui distingue une copie de l'atelier d'une autre : nom, slug, comptes. L'atelier de
     * démonstration du seed utilise {@link #showcase()} ; un atelier d'essai en libre accès reçoit
     * des adresses dans un domaine qui n'existe pas et le drapeau {@code demo}.
     */
    public record Identity(String garageName, String slug, String siret, String ownerEmail, String mechanicEmail,
                           String clientAccountEmail, boolean demo, LocalDateTime demoExpiresAt, boolean bike) {

        public static Identity showcase() {
            return new Identity("Garage des Tilleuls", SLUG, "91234567500017", "demo@monpetitatelier.fr",
                    "demo.meca@monpetitatelier.fr", "camille.durand@example.com", false, null, false);
        }

        /** Atelier vélo de démonstration, même principe que le Garage des Tilleuls. */
        public static Identity bikeShowcase() {
            return new Identity("Atelier Rayon Vert", BIKE_SLUG, "92384715600018", "demo.velo@monpetitatelier.fr",
                    "demo.velo.meca@monpetitatelier.fr", "lea.martin@example.com", false, null, true);
        }
    }

    /** Atelier créé et son gérant. */
    public record Seeded(Garage garage, User owner) {
    }

    public static final String SLUG = "garage-des-tilleuls";
    public static final String BIKE_SLUG = "atelier-rayon-vert";

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private final GarageRepository garageRepository;
    private final UserRepository userRepository;
    private final GarageServiceRepository garageServiceRepository;
    private final ClientRepository clientRepository;
    private final VehicleRepository vehicleRepository;
    private final AppointmentRepository appointmentRepository;
    private final AppointmentMessageRepository appointmentMessageRepository;
    private final AvailabilityRepository availabilityRepository;
    private final ClosureDayRepository closureDayRepository;
    private final RepairOrderRepository repairOrderRepository;
    private final QuoteRepository quoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoicePaymentRepository invoicePaymentRepository;
    private final InspectionReportRepository inspectionReportRepository;
    private final VehicleReceptionRepository vehicleReceptionRepository;
    private final NotificationRepository notificationRepository;
    private final InternalNoteRepository internalNoteRepository;
    private final GarageModuleService garageModuleService;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;

    /** Ligne de document : montants HT, la TVA et le TTC sont calculés comme le fait l'application. */
    private record Line(String description, int quantity, String unitPriceHt, String type) {
        static Line part(String description, int quantity, String unitPriceHt) {
            return new Line(description, quantity, unitPriceHt, "PART");
        }

        static Line labor(String description, int quantity, String unitPriceHt) {
            return new Line(description, quantity, unitPriceHt, "LABOR");
        }
    }

    private static final BigDecimal TVA = new BigDecimal("20.00");

    private Garage garage;
    private LocalDate today;
    private BigDecimal hourlyRate;
    private final Map<String, Integer> numberCounters = new HashMap<>();
    /** Dates de création et de dernière modification à réécrire une fois tout enregistré. */
    private final List<Runnable> backdating = new ArrayList<>();

    public void seed(String encodedPassword) {
        seed(encodedPassword, Identity.showcase());
    }

    /**
     * Synchronisé : le seeder garde son état de travail dans des champs, et plusieurs visiteurs
     * peuvent demander un atelier d'essai en même temps.
     */
    public synchronized Seeded seed(String encodedPassword, Identity identity) {
        today = LocalDate.now();
        numberCounters.clear();
        backdating.clear();
        return identity.bike() ? seedBikeWorkshop(encodedPassword, identity) : seedCarGarage(encodedPassword, identity);
    }

    private Seeded seedCarGarage(String encodedPassword, Identity identity) {
        hourlyRate = new BigDecimal("65.00");

        // ── Atelier ──────────────────────────────────────────────
        garage = garageRepository.save(Garage.builder()
                .name(identity.garageName())
                .slug(identity.slug())
                .siret(identity.siret())
                .tvaIntracommunautaire("FR65912345675")
                .legalForm("SARL")
                .capitalSocial("10 000 €")
                .rcs("912 345 675")
                .rcsCity("Nantes")
                .addressLine1("27 rue des Tilleuls")
                .zipCode("44000")
                .city("Nantes")
                .phone("02 61 91 00 10")
                .email("contact@garage-des-tilleuls.example")
                .description("Garage indépendant toutes marques depuis 2009. Entretien, freinage, "
                        + "pneumatiques, climatisation et diagnostic. Véhicule de courtoisie sur réservation.")
                .garageType(GarageType.AUTO)
                .subscriptionPlan("PRO")
                .defaultTvaRate(TVA)
                .allowedTvaRates("0.00,5.50,10.00,20.00")
                .iban("FR7630006000011234567890189")
                .bic("AGRIFRPP")
                .mediatorName("CM2C - Centre de la Médiation de la Consommation de Conciliateurs de Justice")
                .mediatorUrl("https://www.cm2c.net")
                .facade(new Facade(FacadeBuilding.TOWNHOUSE, FacadeSign.PAINTED, 2, "#C8401C", "#EFE3CF", "#3E6E73", null))
                .certifications("Qualification climatisation (attestation de capacité catégorie V)")
                .onboardingCompleted(true)
                .active(true)
                .directoryListed(!identity.demo())
                .directoryListedAt(identity.demo() ? null : LocalDateTime.now())
                .demo(identity.demo())
                .demoExpiresAt(identity.demoExpiresAt())
                // Position posée d'avance : sans elle, le rattrapage horaire appellerait le service
                // de géocodage pour un atelier qui n'existe pas.
                .latitude(47.2184)
                .longitude(-1.5536)
                .geocodedAt(LocalDateTime.now())
                .build());
        garageModuleService.initializeModulesForGarage(garage);

        User owner = userRepository.save(User.builder()
                .email(identity.ownerEmail()).password(encodedPassword)
                .firstName("Julien").lastName("Lemoine").phone("06 39 98 00 01")
                .role(UserRole.GARAGE_OWNER).garage(garage).enabled(true).build());
        User karim = userRepository.save(User.builder()
                .email(identity.mechanicEmail()).password(encodedPassword)
                .firstName("Karim").lastName("Haddad").phone("06 39 98 00 02")
                .role(UserRole.MECHANIC).garage(garage).enabled(true).build());
        User camilleAccount = userRepository.save(User.builder()
                .email(identity.clientAccountEmail()).password(encodedPassword)
                .firstName("Camille").lastName("Durand").phone("06 39 98 00 11")
                .role(UserRole.CLIENT).enabled(true).build());

        // ── Prestations réservables en ligne ─────────────────────
        GarageService sRevision = service("Révision constructeur", ServiceCategory.SERVICING,
                "Vidange, filtres, contrôle des niveaux et des points de sécurité selon le carnet", 90, "189.00");
        GarageService sVidange = service("Vidange et filtre à huile", ServiceCategory.SERVICING,
                "Huile adaptée à votre moteur et filtre neuf", 45, "79.00");
        GarageService sFreins = service("Freinage avant", ServiceCategory.BRAKES,
                "Plaquettes, contrôle ou remplacement des disques", 90, "160.00");
        GarageService sPneus = service("Montage de pneus", ServiceCategory.TYRES_WHEELS,
                "Montage, valves et équilibrage, à partir de 2 pneus", 45, "40.00");
        GarageService sClim = service("Recharge de climatisation", ServiceCategory.AIR_CONDITIONING,
                "Contrôle d'étanchéité et recharge", 60, "89.00");
        GarageService sDiag = service("Diagnostic électronique", ServiceCategory.DIAGNOSTICS,
                "Lecture des codes défaut, essai et compte rendu", 45, "59.00");
        GarageService sDistrib = service("Kit de distribution", ServiceCategory.TIMING_BELT,
                "Courroie, galets et pompe à eau", 240, "520.00");
        service("Préparation au contrôle technique", ServiceCategory.MOT_PREPARATION,
                "Pré-contrôle des points du contrôle technique et devis si besoin", 45, "49.00");

        // ── Catalogue ────────────────────────────────────────────
        catalog("Main d'oeuvre (1 h)", "Taux horaire atelier", "65.00", "LABOR");
        catalog("Huile 5W30 (5 L)", "Huile moteur norme constructeur", "42.00", "PART");
        catalog("Filtre à huile", "Filtre toutes marques", "12.50", "PART");
        catalog("Filtre à air", "Filtre toutes marques", "18.00", "PART");
        catalog("Filtre d'habitacle", "Filtre à charbon actif", "22.00", "PART");
        catalog("Plaquettes de frein avant", "Jeu de 4 plaquettes", "58.00", "PART");
        catalog("Disques de frein avant (paire)", "Disques ventilés", "96.00", "PART");
        catalog("Pneu 205/55 R16 été", "Pneu de marque premium", "89.00", "PART");
        catalog("Balais d'essuie-glace (paire)", "Balais plats avant", "24.00", "PART");
        catalog("Recharge gaz R1234yf", "Recharge complète", "75.00", "PART");

        // ── Horaires : lun-ven 8h-12h / 14h-18h (deux postes l'après-midi), samedi matin ──
        for (DayOfWeekFlag day : List.of(DayOfWeekFlag.MONDAY, DayOfWeekFlag.TUESDAY,
                DayOfWeekFlag.WEDNESDAY, DayOfWeekFlag.THURSDAY, DayOfWeekFlag.FRIDAY)) {
            availability(day, "08:00", "12:00", 2);
            availability(day, "14:00", "18:00", 2);
        }
        availability(DayOfWeekFlag.SATURDAY, "08:30", "12:00", 1);
        int year = today.getYear();
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year, 12, 25))
                .reason("Noël").garage(garage).build());
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year + 1, 1, 1))
                .reason("Jour de l'an").garage(garage).build());

        // ── Clients et véhicules ─────────────────────────────────
        Client camille = client("Camille", "Durand", identity.clientAccountEmail(), "06 39 98 00 11",
                "14 rue Crébillon", "44000", "Nantes", null, camilleAccount);
        Client bruno = client("Bruno", "Lefèvre", "bruno.lefevre@example.com", "06 39 98 00 12",
                "3 allée des Peupliers", "44300", "Nantes", null, null);
        Client caradec = client("Nathalie", "Caradec", "compta@transports-caradec.example", "02 61 91 00 20",
                "ZA de la Lande, 8 rue de l'Industrie", "44470", "Carquefou",
                "Flotte de 2 utilitaires. Factures à adresser à la comptabilité.", null);
        caradec.setCompanyName("Transports Caradec");
        caradec.setSiren("853216471");
        caradec.setVatNumber("FR39853216471");
        caradec = clientRepository.save(caradec);
        Client helene = client("Hélène", "Morvan", "helene.morvan@example.com", "06 39 98 00 13",
                "52 boulevard des Anglais", "44100", "Nantes", null, null);
        Client antoine = client("Antoine", "Girard", "antoine.girard@example.com", "06 39 98 00 14",
                "9 rue de la Paix", "44400", "Rezé", "Compare les devis, rappeler plutôt qu'écrire", null);
        Client sarah = client("Sarah", "Benoît", "sarah.benoit@example.com", "06 39 98 00 15",
                "21 rue du Calvaire", "44000", "Nantes", null, null);
        Client marc = client("Marc", "Le Gall", "marc.legall@example.com", "06 39 98 00 16",
                "6 impasse des Mouettes", "44800", "Saint-Herblain", "Client depuis 2015", null);
        Client julie = client("Julie", "Robin", "julie.robin@example.com", "06 39 98 00 17",
                "40 quai de Versailles", "44000", "Nantes", null, null);
        Client paul = client("Paul", "Tanguy", "paul.tanguy@example.com", "06 39 98 00 18",
                "12 rue Paul Bellamy", "44000", "Nantes", null, null);
        Client emma = client("Emma", "Rousseau", "emma.rousseau@example.com", "06 39 98 00 19",
                "7 place Viarme", "44000", "Nantes", null, null);
        Client lucas = client("Lucas", "Fontaine", "lucas.fontaine@example.com", "06 39 98 00 20",
                "15 route de Vannes", "44100", "Nantes", null, null);

        Vehicle v3008 = vehicle(camille, "GH-482-PL", "Peugeot", "3008", 2019, "Diesel", 81250,
                today.plusMonths(5), today.plusMonths(11), null);
        Vehicle vClio = vehicle(bruno, "DK-215-MR", "Renault", "Clio IV", 2016, "Essence", 132400,
                today.plusMonths(9), today.plusMonths(12), null);
        Vehicle vMaster = vehicle(caradec, "FT-903-KC", "Renault", "Master", 2020, "Diesel", 148900,
                today.plusMonths(3), today.plusWeeks(3), "Utilitaire de livraison, immobilisation à éviter");
        Vehicle vJumpy = vehicle(caradec, "GA-117-KC", "Citroën", "Jumpy", 2021, "Diesel", 96300,
                today.plusMonths(14), today.plusMonths(4), null);
        Vehicle vYaris = vehicle(helene, "EM-650-TN", "Toyota", "Yaris hybride", 2018, "Hybride", 74100,
                today.plusMonths(7), today.plusMonths(6), null);
        Vehicle vGolf = vehicle(antoine, "CZ-774-HB", "Volkswagen", "Golf VII", 2015, "Diesel", 168300,
                today.plusMonths(2), today.minusWeeks(1), "Distribution jamais remplacée");
        Vehicle vSandero = vehicle(sarah, "FN-238-QD", "Dacia", "Sandero", 2020, "Essence", 45800,
                today.plusMonths(16), today.plusMonths(2), null);
        Vehicle vPicasso = vehicle(marc, "BX-391-LG", "Citroën", "C4 Picasso", 2017, "Diesel", 121700,
                today.plusMonths(4), today.plusMonths(5), null);
        Vehicle vFiat = vehicle(julie, "EV-802-JR", "Fiat", "500", 2019, "Essence", 38900,
                today.plusMonths(10), today, null);
        Vehicle vFocus = vehicle(paul, "DT-556-PT", "Ford", "Focus", 2016, "Diesel", 142000,
                today.minusMonths(1), today.minusMonths(2), "Contrôle technique dépassé");
        Vehicle vCaptur = vehicle(emma, "FR-120-ER", "Renault", "Captur", 2021, "Essence", 58600,
                today.plusMonths(20), today.plusMonths(1), null);
        Vehicle vOctavia = vehicle(lucas, "FS-447-LF", "Skoda", "Octavia", 2020, "Diesel", 103500,
                today.plusMonths(8), today.plusMonths(3), null);

        // ── Camille Durand : l'histoire complète d'un véhicule ───
        // Il y a 14 mois : révision, facturée et payée.
        RepairOrder camilleOld = repairOrder(camille, v3008, karim, RepairOrderStatus.INVOICED,
                "Révision constructeur 60 000 km", today.minusMonths(14), today.minusMonths(14), 61200, 61210,
                Line.part("Huile 5W30 (5 L)", 1, "42.00"), Line.part("Filtre à huile", 1, "12.50"),
                Line.part("Filtre à air", 1, "18.00"), Line.part("Filtre d'habitacle", 1, "22.00"),
                Line.labor("Main d'oeuvre révision", 2, "65.00"));
        Invoice camilleInv1 = invoiceFromOrder(camilleOld, today.minusMonths(14));
        paid(camilleInv1, today.minusMonths(14), PaymentMethod.CB);

        // Il y a 70 jours : vidange, inspection envoyée à la cliente avec deux points à surveiller.
        RepairOrder camillePrev = repairOrder(camille, v3008, karim, RepairOrderStatus.INVOICED,
                "Vidange et contrôle sécurité", today.minusDays(70), today.minusDays(70), 78400, 78410,
                Line.part("Huile 5W30 (5 L)", 1, "42.00"), Line.part("Filtre à huile", 1, "12.50"),
                Line.labor("Main d'oeuvre vidange", 1, "65.00"));
        Invoice camilleInv2 = invoiceFromOrder(camillePrev, today.minusDays(70));
        paid(camilleInv2, today.minusDays(70), PaymentMethod.CB);
        inspection(camillePrev, today.minusDays(70), true,
                "Deux points à surveiller lors du prochain passage.",
                item(InspectionItemCategory.TIRES, "Pneus arrière", InspectionItemStatus.ORANGE, "Usure 3 mm, à prévoir sous 6 mois", 0),
                item(InspectionItemCategory.BRAKES, "Plaquettes avant", InspectionItemStatus.ORANGE, "4 mm restants", 1),
                item(InspectionItemCategory.LIGHTING, "Éclairage et signalisation", InspectionItemStatus.GREEN, null, 2),
                item(InspectionItemCategory.FLUIDS, "Niveaux", InspectionItemStatus.GREEN, null, 3),
                item(InspectionItemCategory.BATTERY, "Batterie", InspectionItemStatus.GREEN, "12,6 V", 4));

        // Aujourd'hui : véhicule sur le pont, PV d'entrée fait, inspection en cours, devis envoyé.
        Appointment camilleToday = appointment(camille, v3008, sRevision, karim, workday(0), "08:30",
                AppointmentStatus.IN_PROGRESS, "Révision + bruit au freinage",
                "J'entends un frottement quand je freine, surtout à basse vitesse.");
        RepairOrder camilleNow = repairOrder(camille, v3008, karim, RepairOrderStatus.IN_PROGRESS,
                "Révision constructeur 80 000 km + contrôle du freinage (bruit signalé par la cliente)",
                today, today, 81250, null,
                Line.part("Huile 5W30 (5 L)", 1, "42.00"), Line.part("Filtre à huile", 1, "12.50"),
                Line.part("Filtre à air", 1, "18.00"), Line.part("Filtre d'habitacle", 1, "22.00"),
                Line.labor("Main d'oeuvre révision", 2, "65.00"));
        camilleNow.setAppointment(camilleToday);
        camilleNow = repairOrderRepository.save(camilleNow);
        reception(camilleNow, earlierToday(8, 40), 81250, "1/2", "Karim Haddad",
                "Véhicule déposé par la cliente, clé unique.",
                receptionItem("Extérieur", "Carrosserie avant", ReceptionItemStatus.OK, null),
                receptionItem("Extérieur", "Portière arrière droite", ReceptionItemStatus.DAMAGED, "Rayure de 10 cm existante"),
                receptionItem("Extérieur", "Jantes", ReceptionItemStatus.DAMAGED, "Jante avant droite frottée"),
                receptionItem("Intérieur", "Sièges et tableau de bord", ReceptionItemStatus.OK, null),
                receptionItem("Équipements", "Gilet et triangle", ReceptionItemStatus.OK, null),
                receptionItem("Équipements", "Roue de secours", ReceptionItemStatus.OK, null));
        inspection(camilleNow, today, false,
                "Plaquettes avant à remplacer : origine du bruit. Disques sous la cote minimale.",
                item(InspectionItemCategory.BRAKES, "Plaquettes avant", InspectionItemStatus.RED, "2 mm, témoin d'usure au contact du disque", 0),
                item(InspectionItemCategory.BRAKES, "Disques avant", InspectionItemStatus.RED, "Sous la cote minimale (24,4 mm pour 25 mm)", 1),
                item(InspectionItemCategory.TIRES, "Pneus arrière", InspectionItemStatus.ORANGE, "Usure 2,5 mm, à remplacer avant l'hiver", 2),
                item(InspectionItemCategory.WINDSHIELD, "Balais d'essuie-glace", InspectionItemStatus.ORANGE, "Traces sur le pare-brise", 3),
                item(InspectionItemCategory.LIGHTING, "Éclairage et signalisation", InspectionItemStatus.GREEN, null, 4),
                item(InspectionItemCategory.FLUIDS, "Niveaux", InspectionItemStatus.GREEN, null, 5),
                item(InspectionItemCategory.BATTERY, "Batterie", InspectionItemStatus.GREEN, "12,5 V", 6),
                item(InspectionItemCategory.SUSPENSION, "Amortisseurs et silentblocs", InspectionItemStatus.GREEN, null, 7));
        Quote camilleQuote = quote(camille, v3008, QuoteStatus.SENT, today, earlierToday(10, 5), today.plusDays(30),
                "Travaux complémentaires relevés lors de la révision. Réalisables dans la journée si accord avant 14 h.",
                Line.part("Plaquettes de frein avant", 1, "58.00"),
                Line.part("Disques de frein avant (paire)", 1, "96.00"),
                Line.labor("Main d'oeuvre freinage", 1, "65.00"),
                Line.part("Pneu 205/55 R16 été", 2, "89.00"),
                Line.labor("Montage et équilibrage", 2, "15.00"),
                Line.part("Balais d'essuie-glace (paire)", 1, "24.00"));
        camilleQuote.setRepairOrder(camilleNow);
        camilleQuote.setComplementary(true);
        camilleQuote.setAppointment(camilleToday);
        quoteRepository.save(camilleQuote);
        message(camilleToday, MessageSender.CLIENT, null, earlierToday(8, 10),
                "Bonjour, je dépose la voiture à 8h30. Pouvez-vous aussi regarder les essuie-glaces ?");
        message(camilleToday, MessageSender.GARAGE, owner, earlierToday(8, 25),
                "Bonjour Camille, c'est noté. Nous vous envoyons un devis si quelque chose est à changer.");
        message(camilleToday, MessageSender.GARAGE, owner, earlierToday(10, 6),
                "Le devis pour les freins, les pneus arrière et les balais est dans votre espace client.");

        // ── Bruno Lefèvre : travaux terminés il y a 4 jours, pas encore facturés ──
        Appointment brunoApt = appointment(bruno, vClio, sDiag, karim, today.minusDays(6), "09:00",
                AppointmentStatus.COMPLETED, "Embrayage qui patine", "La pédale d'embrayage est dure et ça patine en côte.");
        RepairOrder brunoOrder = repairOrder(bruno, vClio, karim, RepairOrderStatus.COMPLETED,
                "Remplacement du kit d'embrayage", today.minusDays(6), today.minusDays(4), 132250, 132400,
                Line.part("Kit embrayage (3 pièces)", 1, "245.00"),
                Line.part("Butée hydraulique", 1, "88.00"),
                Line.labor("Main d'oeuvre embrayage", 5, "65.00"));
        brunoOrder.setAppointment(brunoApt);
        repairOrderRepository.save(brunoOrder);

        // ── Transports Caradec : client professionnel, facture échue partiellement réglée ──
        Invoice caradecOverdue = invoice(caradec, null, null, today.minusDays(40), today.minusDays(10),
                OperationCategory.MIXED, "Entretien Renault Master FT-903-KC",
                Line.part("Huile 5W30 (5 L)", 2, "42.00"), Line.part("Filtre à huile", 1, "12.50"),
                Line.part("Filtre à gazole", 1, "38.00"), Line.part("Plaquettes de frein avant", 1, "72.00"),
                Line.part("Disques de frein avant (paire)", 1, "148.00"),
                Line.labor("Main d'oeuvre", 4, "65.00"), Line.labor("Diagnostic électronique", 1, "59.00"));
        payment(caradecOverdue, new BigDecimal("400.00"), today.minusDays(12), PaymentMethod.VIREMENT, "Acompte reçu");
        caradecOverdue.setStatus(InvoiceStatus.PARTIALLY_PAID);
        invoiceRepository.save(caradecOverdue);
        Invoice caradecPaid = invoice(caradec, null, null, today.minusDays(24), today.plusDays(6),
                OperationCategory.MIXED, "Pneumatiques Citroën Jumpy GA-117-KC",
                Line.part("Pneu utilitaire 215/65 R16", 2, "118.00"), Line.labor("Montage et équilibrage", 2, "15.00"));
        paid(caradecPaid, today.minusDays(3), PaymentMethod.VIREMENT);
        appointment(caradec, vMaster, sRevision, karim, workday(3), "08:00", AppointmentStatus.CONFIRMED,
                "Révision, prêt d'un utilitaire demandé", null);

        // ── Hélène Morvan : en attente d'une pièce, livraison en retard ──
        RepairOrder heleneOrder = repairOrder(helene, vYaris, karim, RepairOrderStatus.WAITING_PARTS,
                "Climatisation inopérante : compresseur hors service", today.minusDays(5), today.minusDays(3), 74100, null,
                Line.part("Compresseur de climatisation", 1, "465.00"),
                Line.part("Recharge gaz R1234yf", 1, "75.00"),
                Line.labor("Main d'oeuvre climatisation", 3, "65.00"));
        heleneOrder.setAwaitedPart("Compresseur de climatisation (réf. 447280-7860)");
        heleneOrder.setPartSupplier("Distributeur pièces Nantes Est");
        heleneOrder.setPartExpectedDate(today.minusDays(1));
        repairOrderRepository.save(heleneOrder);
        appointment(helene, vYaris, sClim, karim, today.minusDays(5), "14:00", AppointmentStatus.COMPLETED,
                "Diagnostic clim : compresseur à remplacer", "La clim souffle chaud.");

        // ── Antoine Girard : devis révisé, envoyé il y a 6 jours, expire bientôt ──
        Quote antoineFirst = quote(antoine, vGolf, QuoteStatus.CANCELLED, today.minusDays(15),
                today.minusDays(15).atTime(17, 0), today.plusDays(15),
                "Kit de distribution avec pompe à eau.",
                Line.part("Kit distribution + pompe à eau", 1, "312.00"),
                Line.part("Liquide de refroidissement (5 L)", 1, "24.00"),
                Line.labor("Main d'oeuvre distribution", 4, "65.00"));
        Quote antoineRevised = quote(antoine, vGolf, QuoteStatus.SENT, today.minusDays(6),
                today.minusDays(6).atTime(11, 30), today.plusDays(2),
                "Révision du devis : kit de marque équivalente, main d'oeuvre ajustée après échange avec le client.",
                Line.part("Kit distribution + pompe à eau (équivalent origine)", 1, "268.00"),
                Line.part("Liquide de refroidissement (5 L)", 1, "24.00"),
                Line.labor("Main d'oeuvre distribution", 4, "60.00"));
        antoineRevised.setRevisionOf(antoineFirst);
        quoteRepository.save(antoineRevised);

        // ── Sarah Benoît : réservation en ligne à confirmer, pour demain ──
        appointment(sarah, vSandero, sVidange, null, workday(1), "09:00", AppointmentStatus.PENDING, null,
                "Réservé en ligne. Je peux attendre sur place ?");

        // ── Marc Le Gall : client fidèle ─────────────────────────
        RepairOrder marcOrder = repairOrder(marc, vPicasso, karim, RepairOrderStatus.INVOICED,
                "Freinage avant", today.minusDays(52), today.minusDays(52), 120900, 120910,
                Line.part("Plaquettes de frein avant", 1, "58.00"),
                Line.part("Disques de frein avant (paire)", 1, "96.00"),
                Line.labor("Main d'oeuvre freinage", 1, "65.00"));
        paid(invoiceFromOrder(marcOrder, today.minusDays(52)), today.minusDays(52), PaymentMethod.CHEQUE);
        Invoice marcRecent = invoice(marc, null, null, today.minusDays(6), today.plusDays(24),
                OperationCategory.MIXED, "Recharge de climatisation",
                Line.part("Recharge gaz R1234yf", 1, "75.00"), Line.labor("Contrôle d'étanchéité", 1, "25.00"));
        paid(marcRecent, today.minusDays(6), PaymentMethod.CB);
        appointment(marc, vPicasso, sPneus, karim, workday(6), "14:00", AppointmentStatus.CONFIRMED,
                "Pneus avant, commandés", null);

        // ── Julie Robin : vidange ce matin ───────────────────────
        appointment(julie, vFiat, sVidange, karim, workday(0), "10:30", AppointmentStatus.CONFIRMED,
                null, "Je dépose la voiture en allant au travail.");
        Invoice julieInv = invoice(julie, null, null, today.minusDays(95), today.minusDays(95),
                OperationCategory.MIXED, "Montage pneus hiver",
                Line.part("Pneu 175/65 R14 hiver", 4, "64.00"), Line.labor("Montage et équilibrage", 4, "15.00"));
        paid(julieInv, today.minusDays(95), PaymentMethod.CB);

        // ── Paul Tanguy : lapin la semaine dernière, CT dépassé ──
        appointment(paul, vFocus, sDiag, karim, today.minusDays(8), "15:00", AppointmentStatus.NO_SHOW,
                "Ne s'est pas présenté, injoignable", null);

        // ── Emma Rousseau : devis signé en ligne, intervention planifiée ──
        Quote emmaQuote = quote(emma, vCaptur, QuoteStatus.ACCEPTED, today.minusDays(4),
                today.minusDays(4).atTime(16, 20), today.plusDays(26),
                "Remplacement des 4 pneus et parallélisme.",
                Line.part("Pneu 215/60 R17 4 saisons", 4, "112.00"),
                Line.labor("Montage et équilibrage", 4, "15.00"),
                Line.labor("Réglage du parallélisme", 1, "69.00"));
        emmaQuote.setSignedAt(today.minusDays(3).atTime(20, 47));
        emmaQuote.setSignatureIp("192.0.2.44");
        emmaQuote.setSignatureUserAgent("Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X)");
        quoteRepository.save(emmaQuote);
        appointment(emma, vCaptur, sPneus, karim, workday(2), "14:00", AppointmentStatus.CONFIRMED,
                "Pneus reçus, devis signé", null);
        Invoice emmaOld = invoice(emma, null, null, today.minusDays(33), today.minusDays(33),
                OperationCategory.MIXED, "Révision constructeur",
                Line.part("Huile 5W40 (5 L)", 1, "44.00"), Line.part("Filtre à huile", 1, "12.50"),
                Line.part("Filtre à air", 1, "18.00"), Line.labor("Main d'oeuvre révision", 2, "65.00"));
        paid(emmaOld, today.minusDays(33), PaymentMethod.CB);

        // ── Lucas Fontaine : nouveau client, diagnostic cet après-midi ──
        appointment(lucas, vOctavia, sDiag, karim, workday(0), "14:00", AppointmentStatus.CONFIRMED,
                null, "Voyant moteur orange allumé depuis hier.");

        // ── Planning des deux semaines ───────────────────────────
        appointment(bruno, vClio, sVidange, karim, workday(4), "09:30", AppointmentStatus.CONFIRMED, null, null);
        appointment(caradec, vJumpy, sFreins, karim, workday(5), "08:00", AppointmentStatus.CONFIRMED,
                "Bruit de freinage signalé par le chauffeur", null);
        appointment(antoine, vGolf, sDistrib, karim, workday(7), "08:00", AppointmentStatus.PENDING,
                "Sous réserve d'acceptation du devis", null);
        appointment(julie, vFiat, sClim, null, workday(8), "15:00", AppointmentStatus.PENDING, null,
                "Réservé en ligne.");
        appointment(helene, vYaris, sClim, karim, workday(4), "14:00", AppointmentStatus.CONFIRMED,
                "Pose du compresseur si livré", null);

        // ── Activité des trois derniers mois (tableau de bord) ───
        Invoice hist1 = invoice(lucas, null, null, today.minusDays(61), today.minusDays(61),
                OperationCategory.SERVICES, "Pré-contrôle technique",
                Line.labor("Préparation au contrôle technique", 1, "49.00"));
        paid(hist1, today.minusDays(61), PaymentMethod.ESPECES);
        Invoice hist2 = invoice(antoine, null, null, today.minusDays(80), today.minusDays(80),
                OperationCategory.MIXED, "Vidange",
                Line.part("Huile 5W30 (5 L)", 1, "42.00"), Line.part("Filtre à huile", 1, "12.50"),
                Line.labor("Main d'oeuvre vidange", 1, "65.00"));
        paid(hist2, today.minusDays(80), PaymentMethod.CB);
        Invoice hist3 = invoice(sarah, null, null, today.minusDays(10), today.minusDays(10),
                OperationCategory.MIXED, "Batterie",
                Line.part("Batterie 60 Ah", 1, "119.00"), Line.labor("Remplacement et initialisation", 1, "30.00"));
        paid(hist3, today.minusDays(10), PaymentMethod.CB);
        Invoice hist4 = invoice(paul, null, null, today.minusDays(9), today.plusDays(21),
                OperationCategory.MIXED, "Ampoules et balais",
                Line.part("Ampoule H7 (paire)", 1, "19.00"), Line.part("Balais d'essuie-glace (paire)", 1, "24.00"),
                Line.labor("Main d'oeuvre", 1, "20.00"));
        hist4.setNotes("Règlement à réception.");
        invoiceRepository.save(hist4);

        // ── Notes, notifications ─────────────────────────────────
        internalNoteRepository.save(InternalNote.builder()
                .garage(garage).author(owner).entityType(NoteEntityType.CLIENT).entityId(caradec.getId())
                .important(true)
                .content("Paiement par virement à 30 jours. Toujours envoyer la facture à la comptabilité, "
                        + "pas au chauffeur.")
                .build());
        internalNoteRepository.save(InternalNote.builder()
                .garage(garage).author(karim).entityType(NoteEntityType.VEHICLE).entityId(vGolf.getId())
                .content("Suintement d'huile au carter, à surveiller au prochain passage.")
                .build());

        notify(owner, NotificationType.NEW_MESSAGE, "Nouveau message de Camille Durand",
                "« Pouvez-vous aussi regarder les essuie-glaces ? » — RDV révision Peugeot 3008", false);
        notify(owner, NotificationType.APPOINTMENT_CONFIRMATION, "Nouvelle réservation en ligne",
                "Sarah Benoît a réservé « Vidange et filtre à huile » le "
                        + workday(1).format(DateTimeFormatter.ofPattern("dd/MM")) + " à 09:00. À confirmer.", false);
        notify(owner, NotificationType.QUOTE_ACCEPTED, "Devis accepté",
                "Emma Rousseau a signé en ligne le devis " + emmaQuote.getQuoteNumber() + ".", false);
        notify(owner, NotificationType.INVOICE_PAID, "Virement reçu",
                "Transports Caradec a réglé la facture " + caradecPaid.getInvoiceNumber() + ".", true);
        notify(owner, NotificationType.QUOTE_SENT, "Devis envoyé",
                "Le devis " + camilleQuote.getQuoteNumber() + " a été envoyé à Camille Durand.", true);

        entityManager.flush();
        backdating.forEach(Runnable::run);
        // Les entités gérées gardent leurs dates en mémoire : sans clear, un flush ultérieur
        // pourrait réécrire updated_at par-dessus les dates posées ci-dessus.
        entityManager.clear();

        log.info("  Atelier « {} » ({}) créé : 11 clients, 12 véhicules", garage.getName(),
                identity.demo() ? "essai en libre accès" : "démonstration");
        return new Seeded(garage, owner);
    }

    /**
     * Atelier vélo « Atelier Rayon Vert » : la même journée cohérente que le Garage des Tilleuls,
     * avec des vélos (sans plaque ni kilométrage) et les catégories d'inspection vélo. Chaque
     * ligne de « À traiter aujourd'hui » a sa cause : pièce en retard sur un cargo, travaux
     * terminés à facturer, réservation en ligne à confirmer, devis qui expire, facture échue.
     */
    private Seeded seedBikeWorkshop(String encodedPassword, Identity identity) {
        hourlyRate = new BigDecimal("50.00");

        // ── Atelier ──────────────────────────────────────────────
        garage = garageRepository.save(Garage.builder()
                .name(identity.garageName())
                .slug(identity.slug())
                .siret(identity.siret())
                .tvaIntracommunautaire("FR56923847156")
                .legalForm("SAS")
                .capitalSocial("5 000 €")
                .rcs("923 847 156")
                .rcsCity("Nantes")
                .addressLine1("9 rue des Rayons")
                .zipCode("44200")
                .city("Nantes")
                .phone("02 61 91 00 30")
                .email("contact@atelier-rayon-vert.example")
                .description("Atelier vélo indépendant sur l'île de Nantes. Révision, réparation et entretien "
                        + "de tous les vélos : route, VTT, ville, vélos électriques et vélos cargo.")
                .garageType(GarageType.CYCLE)
                .subscriptionPlan("PRO")
                .defaultTvaRate(TVA)
                .allowedTvaRates("0.00,5.50,10.00,20.00")
                .iban("FR7630006000019876543210127")
                .bic("AGRIFRPP")
                .mediatorName("CM2C - Centre de la Médiation de la Consommation de Conciliateurs de Justice")
                .mediatorUrl("https://www.cm2c.net")
                .facade(new Facade(FacadeBuilding.TOWNHOUSE, FacadeSign.MODERN, 1, "#2D6A4F", "#F3E7D3", "#2D6A4F", null))
                .certifications("Technicien cycles certifié (CQP), réparateur agréé Bosch eBike")
                .onboardingCompleted(true)
                .active(true)
                .directoryListed(!identity.demo())
                .directoryListedAt(identity.demo() ? null : LocalDateTime.now())
                .demo(identity.demo())
                .demoExpiresAt(identity.demoExpiresAt())
                .latitude(47.2063)
                .longitude(-1.5440)
                .geocodedAt(LocalDateTime.now())
                .build());
        garageModuleService.initializeModulesForGarage(garage);

        User owner = userRepository.save(User.builder()
                .email(identity.ownerEmail()).password(encodedPassword)
                .firstName("Élodie").lastName("Garnier").phone("06 39 98 00 31")
                .role(UserRole.GARAGE_OWNER).garage(garage).enabled(true).build());
        User hugo = userRepository.save(User.builder()
                .email(identity.mechanicEmail()).password(encodedPassword)
                .firstName("Hugo").lastName("Perrin").phone("06 39 98 00 32")
                .role(UserRole.MECHANIC).garage(garage).enabled(true).build());
        User leaAccount = userRepository.save(User.builder()
                .email(identity.clientAccountEmail()).password(encodedPassword)
                .firstName("Léa").lastName("Martin").phone("06 39 98 00 41")
                .role(UserRole.CLIENT).enabled(true).build());

        // ── Prestations réservables en ligne ─────────────────────
        GarageService sRevision = service("Révision vélo", ServiceCategory.SERVICING,
                "Réglage des freins et des vitesses, serrages, graissage, contrôle complet", 60, "65.00");
        GarageService sRevisionVae = service("Révision vélo électrique", ServiceCategory.SERVICING,
                "Révision complète, diagnostic de la batterie et du moteur, mise à jour logicielle", 90, "95.00");
        GarageService sCrevaison = service("Réparation crevaison", ServiceCategory.TYRES_WHEELS,
                "Démontage, réparation ou remplacement de la chambre à air", 30, "15.00");
        GarageService sFreins = service("Réglage des freins", ServiceCategory.BRAKES,
                "Réglage et contrôle des patins ou plaquettes, purge sur devis", 30, "15.00");
        service("Réglage des vitesses", ServiceCategory.DRIVETRAIN,
                "Réglage des dérailleurs avant et arrière", 30, "15.00");
        service("Changement de chaîne", ServiceCategory.DRIVETRAIN,
                "Contrôle d'usure et remplacement de la chaîne, pièce en sus", 30, "15.00");
        service("Dévoilage de roue", ServiceCategory.TYRES_WHEELS,
                "Dévoilage et tension des rayons", 30, "20.00");
        GarageService sDiagVae = service("Diagnostic vélo électrique", ServiceCategory.BATTERY_ELECTRICAL,
                "Lecture des codes défaut, test de la batterie et du moteur, compte rendu", 60, "45.00");

        // ── Catalogue ────────────────────────────────────────────
        catalog("Main d'oeuvre (1 h)", "Taux horaire atelier", "50.00", "LABOR");
        catalog("Chambre à air 700x28-35", "Valve Presta", "7.50", "PART");
        catalog("Chambre à air 26 pouces", "Valve Schrader", "7.50", "PART");
        catalog("Pneu 700x40 anti-crevaison", "Pneu renforcé, usage urbain et VAE", "34.00", "PART");
        catalog("Plaquettes de frein à disque (paire)", "Composé organique", "21.00", "PART");
        catalog("Patins de frein V-Brake (paire)", "Patins cartouche", "9.00", "PART");
        catalog("Chaîne 9 vitesses", "Chaîne avec attache rapide", "22.00", "PART");
        catalog("Chaîne VAE renforcée", "Chaîne 10 vitesses pour vélo électrique", "35.00", "PART");
        catalog("Cassette 9 vitesses", "11-34 dents", "39.00", "PART");
        catalog("Câble et gaine de dérailleur", "Kit complet", "12.00", "PART");
        catalog("Disque de frein 180 mm", "Disque 6 trous", "32.00", "PART");

        // ── Horaires : lun-ven 9h-12h30 / 14h-19h (deux postes), samedi en continu ──
        for (DayOfWeekFlag day : List.of(DayOfWeekFlag.MONDAY, DayOfWeekFlag.TUESDAY,
                DayOfWeekFlag.WEDNESDAY, DayOfWeekFlag.THURSDAY, DayOfWeekFlag.FRIDAY)) {
            availability(day, "09:00", "12:30", 2);
            availability(day, "14:00", "19:00", 2);
        }
        availability(DayOfWeekFlag.SATURDAY, "09:30", "17:00", 1);
        int year = today.getYear();
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year, 12, 25))
                .reason("Noël").garage(garage).build());
        closureDayRepository.save(ClosureDay.builder().closureDate(LocalDate.of(year + 1, 1, 1))
                .reason("Jour de l'an").garage(garage).build());

        // ── Clients et vélos ─────────────────────────────────────
        Client lea = client("Léa", "Martin", identity.clientAccountEmail(), "06 39 98 00 41",
                "18 rue de Strasbourg", "44000", "Nantes", "Va au travail à vélo tous les jours", leaAccount);
        Client thomas = client("Thomas", "Riou", "thomas.riou@example.com", "06 39 98 00 42",
                "4 rue des Olivettes", "44000", "Nantes", "Dépose les enfants à l'école en cargo", null);
        Client nadia = client("Nadia", "Bensaïd", "nadia.bensaid@example.com", "06 39 98 00 43",
                "31 boulevard Victor Hugo", "44200", "Nantes", null, null);
        Client coursiers = client("Yanis", "Cherif", "compta@coursiers-nantais.example", "02 61 91 00 40",
                "2 rue de l'Échappée", "44200", "Nantes",
                "Flotte de vélos cargo de livraison. Factures à la comptabilité.", null);
        coursiers.setCompanyName("Les Coursiers Nantais");
        coursiers.setSiren("884127630");
        coursiers.setVatNumber("FR61884127630");
        coursiers = clientRepository.save(coursiers);
        Client vincent = client("Vincent", "Hamon", "vincent.hamon@example.com", "06 39 98 00 44",
                "7 rue du Coudray", "44000", "Nantes", "Fait du VTT tous les week-ends", null);
        Client manon = client("Manon", "Tessier", "manon.tessier@example.com", "06 39 98 00 45",
                "22 rue Mercœur", "44000", "Nantes", null, null);
        Client olivier = client("Olivier", "Caron", "olivier.caron@example.com", "06 39 98 00 46",
                "10 rue Fouré", "44000", "Nantes", null, null);
        Client ines = client("Inès", "Lambert", "ines.lambert@example.com", "06 39 98 00 47",
                "56 route de Clisson", "44200", "Nantes", null, null);
        Client julien = client("Julien", "Pagès", "julien.pages@example.com", "06 39 98 00 48",
                "3 rue Lamoricière", "44100", "Nantes", null, null);

        Vehicle bLea = bike(lea, "Moustache", "Samedi 28.3", 2022, BikeType.ELECTRIC, "WAV22M0418372",
                today.plusMonths(5), null);
        Vehicle bThomas = bike(thomas, "Urban Arrow", "Family", 2021, BikeType.CARGO, "UA21F00918",
                today.plusMonths(2), "Vélo cargo familial, ne pas immobiliser plus de deux jours si possible");
        Vehicle bNadia = bike(nadia, "Specialized", "Allez Sport", 2019, BikeType.ROAD, "WSBC60412873K",
                today.plusMonths(10), null);
        Vehicle bCoursier1 = bike(coursiers, "Douze Cycles", "G4", 2022, BikeType.CARGO, "DZG4-22-0731",
                today.plusWeeks(2), "Vélo n° 1 de la flotte");
        Vehicle bCoursier2 = bike(coursiers, "Douze Cycles", "G4", 2022, BikeType.CARGO, "DZG4-22-0732",
                today.plusMonths(3), "Vélo n° 2 de la flotte");
        Vehicle bVincent = bike(vincent, "Rockrider", "ST 540", 2020, BikeType.MOUNTAIN, "RR540-20-883214",
                today.plusMonths(4), null);
        Vehicle bManon = bike(manon, "Gitane", "City", 2017, BikeType.CITY, "GT17C204551",
                today.minusWeeks(2), null);
        Vehicle bOlivier = bike(olivier, "Peugeot", "LC01", 2015, BikeType.CITY, null, null, null);
        Vehicle bInes = bike(ines, "Trek", "Allant+ 7", 2023, BikeType.ELECTRIC, "WTU318C9182T",
                today.plusMonths(6), null);
        Vehicle bJulien = bike(julien, "B'Twin", "Riverside 500", 2021, BikeType.CITY, "WTU214A07391", null, null);

        // ── Léa Martin : l'histoire complète d'un vélo électrique ─
        // Il y a 8 mois : révision, facturée et payée.
        RepairOrder leaOld = repairOrder(lea, bLea, hugo, RepairOrderStatus.INVOICED,
                "Révision vélo électrique", today.minusMonths(8), today.minusMonths(8), null, null,
                Line.labor("Forfait révision vélo électrique", 1, "79.00"),
                Line.part("Chaîne VAE renforcée", 1, "35.00"));
        paid(invoiceFromOrder(leaOld, today.minusMonths(8)), today.minusMonths(8), PaymentMethod.CB);

        // Il y a 70 jours : crevaison, inspection envoyée avec deux points à surveiller.
        RepairOrder leaPrev = repairOrder(lea, bLea, hugo, RepairOrderStatus.INVOICED,
                "Crevaison roue arrière et contrôle de sécurité", today.minusDays(70), today.minusDays(70), null, null,
                Line.part("Chambre à air 700x28-35", 1, "7.50"),
                Line.labor("Réparation crevaison roue arrière (moteur dans le moyeu)", 1, "20.00"));
        paid(invoiceFromOrder(leaPrev, today.minusDays(70)), today.minusDays(70), PaymentMethod.CB);
        inspection(leaPrev, today.minusDays(70), true,
                "Deux points à surveiller lors de la prochaine révision.",
                item(InspectionItemCategory.TIRES, "Pneu arrière", InspectionItemStatus.ORANGE, "Usure visible, à prévoir dans 2 à 3 mois", 0),
                item(InspectionItemCategory.BRAKES, "Frein arrière (patins ou plaquettes)", InspectionItemStatus.ORANGE, "Plaquettes à 1,5 mm", 1),
                item(InspectionItemCategory.DRIVETRAIN, "Chaîne (usure)", InspectionItemStatus.GREEN, null, 2),
                item(InspectionItemCategory.LIGHTING, "Éclairage", InspectionItemStatus.GREEN, null, 3),
                item(InspectionItemCategory.BATTERY, "Batterie", InspectionItemStatus.GREEN, "Capacité 93 %", 4));

        // Aujourd'hui : vélo à l'atelier, PV d'entrée fait, inspection en cours, devis envoyé.
        Appointment leaToday = appointment(lea, bLea, sRevisionVae, hugo, workday(0), "09:30",
                AppointmentStatus.IN_PROGRESS, "Révision + frein arrière qui siffle",
                "Le frein arrière siffle beaucoup depuis une semaine.");
        RepairOrder leaNow = repairOrder(lea, bLea, hugo, RepairOrderStatus.IN_PROGRESS,
                "Révision vélo électrique + contrôle du frein arrière (sifflement signalé par la cliente)",
                today, today, null, null,
                Line.labor("Forfait révision vélo électrique", 1, "79.00"),
                Line.labor("Mise à jour logicielle du moteur", 1, "10.00"));
        leaNow.setAppointment(leaToday);
        leaNow = repairOrderRepository.save(leaNow);
        reception(leaNow, earlierToday(9, 35), null, null, "Hugo Perrin",
                "Vélo déposé par la cliente avec sa batterie, sans le chargeur.",
                receptionItem("Cadre", "Cadre et fourche", ReceptionItemStatus.DAMAGED, "Éclat de peinture sur le hauban droit"),
                receptionItem("Roues", "Roues et pneus", ReceptionItemStatus.OK, null),
                receptionItem("Équipements", "Écran et commande", ReceptionItemStatus.OK, null),
                receptionItem("Équipements", "Batterie", ReceptionItemStatus.OK, "Chargée à 60 %"),
                receptionItem("Équipements", "Antivol et sacoche", ReceptionItemStatus.OK, "Laissés avec le vélo"));
        inspection(leaNow, today, false,
                "Plaquettes arrière usées jusqu'au métal : origine du sifflement. Pneu arrière à remplacer.",
                item(InspectionItemCategory.BRAKES, "Frein arrière (patins ou plaquettes)", InspectionItemStatus.RED, "Plaquettes au métal, disque marqué", 0),
                item(InspectionItemCategory.TIRES, "Pneu arrière", InspectionItemStatus.RED, "Usé jusqu'à la carcasse, risque de crevaison", 1),
                item(InspectionItemCategory.LIGHTING, "Éclairage", InspectionItemStatus.ORANGE, "Feu arrière intermittent, connecteur oxydé", 2),
                item(InspectionItemCategory.BRAKES, "Frein avant (patins ou plaquettes)", InspectionItemStatus.GREEN, "Plaquettes à 2,5 mm", 3),
                item(InspectionItemCategory.TIRES, "Pneu avant", InspectionItemStatus.GREEN, null, 4),
                item(InspectionItemCategory.WHEELS, "Roue arrière (voile, rayons, moyeu)", InspectionItemStatus.GREEN, null, 5),
                item(InspectionItemCategory.DRIVETRAIN, "Chaîne (usure)", InspectionItemStatus.GREEN, "Allongement 0,3 %", 6),
                item(InspectionItemCategory.DRIVETRAIN, "Cassette et plateaux", InspectionItemStatus.GREEN, null, 7),
                item(InspectionItemCategory.FRAME, "Direction (jeu, potence, cintre)", InspectionItemStatus.GREEN, null, 8),
                item(InspectionItemCategory.BATTERY, "Batterie", InspectionItemStatus.GREEN, "Capacité 91 %, 412 cycles", 9),
                item(InspectionItemCategory.BATTERY, "Moteur et écran", InspectionItemStatus.GREEN, "Aucun code défaut", 10));
        Quote leaQuote = quote(lea, bLea, QuoteStatus.SENT, today, earlierToday(10, 40), today.plusDays(30),
                "Travaux relevés pendant la révision. Vélo prêt ce soir si accord avant 15 h.",
                Line.part("Plaquettes de frein à disque (paire)", 1, "21.00"),
                Line.part("Pneu 700x40 anti-crevaison", 1, "34.00"),
                Line.labor("Montage pneu arrière et plaquettes", 1, "25.00"),
                Line.part("Connecteur de feu arrière", 1, "8.00"),
                Line.labor("Réparation du câblage du feu arrière", 1, "10.00"));
        leaQuote.setRepairOrder(leaNow);
        leaQuote.setComplementary(true);
        leaQuote.setAppointment(leaToday);
        quoteRepository.save(leaQuote);
        message(leaToday, MessageSender.CLIENT, null, earlierToday(9, 5),
                "Bonjour, je dépose le vélo à 9h30. Le feu arrière clignote tout seul aussi.");
        message(leaToday, MessageSender.GARAGE, owner, earlierToday(9, 20),
                "Bonjour Léa, c'est noté, nous regardons aussi l'éclairage.");
        message(leaToday, MessageSender.GARAGE, owner, earlierToday(10, 41),
                "Le devis pour le frein, le pneu arrière et le feu est dans votre espace client.");

        // ── Thomas Riou : cargo en attente d'une pièce, livraison en retard ──
        appointment(thomas, bThomas, sDiagVae, hugo, today.minusDays(6), "14:00", AppointmentStatus.COMPLETED,
                "Diagnostic : capteur de couple défaillant", "L'assistance coupe dans les montées avec les enfants.");
        RepairOrder thomasOrder = repairOrder(thomas, bThomas, hugo, RepairOrderStatus.WAITING_PARTS,
                "Assistance qui coupe en charge : capteur de couple à remplacer", today.minusDays(6), today.minusDays(4),
                null, null,
                Line.part("Capteur de couple", 1, "189.00"),
                Line.labor("Main d'oeuvre moteur", 2, "50.00"));
        thomasOrder.setAwaitedPart("Capteur de couple (réf. BDU-TS-450)");
        thomasOrder.setPartSupplier("Grossiste cycles Ouest");
        thomasOrder.setPartExpectedDate(today.minusDays(2));
        repairOrderRepository.save(thomasOrder);

        // ── Nadia Bensaïd : transmission changée il y a 4 jours, pas encore facturée ──
        Appointment nadiaApt = appointment(nadia, bNadia, sRevision, hugo, today.minusDays(5), "10:00",
                AppointmentStatus.COMPLETED, "Transmission usée", "Les vitesses sautent en danseuse.");
        RepairOrder nadiaOrder = repairOrder(nadia, bNadia, hugo, RepairOrderStatus.COMPLETED,
                "Remplacement de la transmission (chaîne, cassette, câble)", today.minusDays(5), today.minusDays(4),
                null, null,
                Line.part("Chaîne 11 vitesses", 1, "32.00"),
                Line.part("Cassette 11 vitesses 11-32", 1, "59.00"),
                Line.part("Câble et gaine de dérailleur", 1, "12.00"),
                Line.labor("Main d'oeuvre transmission et réglage", 1, "50.00"));
        nadiaOrder.setAppointment(nadiaApt);
        repairOrderRepository.save(nadiaOrder);

        // ── Les Coursiers Nantais : client professionnel, facture échue partiellement réglée ──
        Invoice coursiersOverdue = invoice(coursiers, null, null, today.minusDays(40), today.minusDays(10),
                OperationCategory.MIXED, "Entretien mensuel de la flotte (2 vélos cargo)",
                Line.part("Plaquettes de frein à disque (paire)", 4, "21.00"),
                Line.part("Pneu cargo 20 pouces renforcé", 2, "32.00"),
                Line.part("Chaîne 9 vitesses", 2, "22.00"),
                Line.labor("Main d'oeuvre", 3, "50.00"));
        payment(coursiersOverdue, new BigDecimal("150.00"), today.minusDays(12), PaymentMethod.VIREMENT, "Acompte reçu");
        coursiersOverdue.setStatus(InvoiceStatus.PARTIALLY_PAID);
        invoiceRepository.save(coursiersOverdue);
        Invoice coursiersPaid = invoice(coursiers, null, null, today.minusDays(20), today.plusDays(10),
                OperationCategory.MIXED, "Dévoilage et rayons, vélo n° 2",
                Line.part("Rayons inox (lot de 6)", 1, "9.00"), Line.labor("Dévoilage roue arrière", 1, "20.00"));
        paid(coursiersPaid, today.minusDays(3), PaymentMethod.VIREMENT);
        appointment(coursiers, bCoursier1, sRevision, hugo, workday(3), "09:00", AppointmentStatus.CONFIRMED,
                "Révision du vélo n° 1, à rendre le jour même", null);

        // ── Vincent Hamon : devis envoyé il y a 6 jours, expire bientôt ──
        quote(vincent, bVincent, QuoteStatus.SENT, today.minusDays(6), today.minusDays(6).atTime(18, 15),
                today.plusDays(2),
                "Révision de la fourche et purge des freins hydrauliques. Prévoir 48 h d'immobilisation.",
                Line.part("Kit joints et huile de fourche", 1, "28.00"),
                Line.labor("Révision de fourche", 1, "60.00"),
                Line.part("Huile minérale de frein", 1, "9.00"),
                Line.labor("Purge des freins avant et arrière", 1, "30.00"));

        // ── Manon Tessier : réservation en ligne à confirmer, pour demain ──
        appointment(manon, bManon, sRevision, null, workday(1), "09:30", AppointmentStatus.PENDING, null,
                "Réservé en ligne. Les vitesses sautent et le frein avant frotte.");

        // ── Olivier Caron : lapin la semaine dernière ──
        appointment(olivier, bOlivier, sFreins, hugo, today.minusDays(8), "17:30", AppointmentStatus.NO_SHOW,
                "Ne s'est pas présenté, injoignable", null);

        // ── Inès Lambert : devis signé en ligne, intervention planifiée ──
        Quote inesQuote = quote(ines, bInes, QuoteStatus.ACCEPTED, today.minusDays(4),
                today.minusDays(4).atTime(16, 20), today.plusDays(26),
                "Révision des 2 000 km et pneus quatre saisons.",
                Line.labor("Forfait révision vélo électrique", 1, "79.00"),
                Line.part("Pneu 700x40 anti-crevaison", 2, "34.00"),
                Line.labor("Montage des pneus", 2, "10.00"));
        inesQuote.setSignedAt(today.minusDays(3).atTime(21, 4));
        inesQuote.setSignatureIp("192.0.2.71");
        inesQuote.setSignatureUserAgent("Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X)");
        quoteRepository.save(inesQuote);
        appointment(ines, bInes, sRevisionVae, hugo, workday(2), "14:00", AppointmentStatus.CONFIRMED,
                "Pneus reçus, devis signé", null);

        // ── Julien Pagès : nouveau client, crevaison cet après-midi ──
        appointment(julien, bJulien, sCrevaison, hugo, workday(0), "14:00", AppointmentStatus.CONFIRMED,
                null, "Crevé ce matin en allant au travail, je passe à la pause.");

        // ── Planning des deux semaines ───────────────────────────
        appointment(nadia, bNadia, sFreins, hugo, workday(4), "18:00", AppointmentStatus.CONFIRMED, null, null);
        appointment(coursiers, bCoursier2, sRevision, hugo, workday(5), "09:00", AppointmentStatus.CONFIRMED,
                "Révision du vélo n° 2", null);
        appointment(vincent, bVincent, sRevision, hugo, workday(7), "09:00", AppointmentStatus.PENDING,
                "Sous réserve d'acceptation du devis", null);
        appointment(thomas, bThomas, sDiagVae, hugo, workday(4), "14:00", AppointmentStatus.CONFIRMED,
                "Pose du capteur de couple si livré", null);

        // ── Activité des trois derniers mois (tableau de bord) ───
        paid(invoice(julien, null, null, today.minusDays(62), today.minusDays(62),
                OperationCategory.MIXED, "Crevaison",
                Line.part("Chambre à air 26 pouces", 1, "7.50"), Line.labor("Réparation crevaison", 1, "12.50")),
                today.minusDays(62), PaymentMethod.ESPECES);
        paid(invoice(vincent, null, null, today.minusDays(81), today.minusDays(81),
                OperationCategory.MIXED, "Révision VTT",
                Line.labor("Forfait révision vélo", 1, "54.00"), Line.part("Patins de frein V-Brake (paire)", 1, "9.00")),
                today.minusDays(81), PaymentMethod.CB);
        paid(invoice(ines, null, null, today.minusDays(30), today.minusDays(30),
                OperationCategory.MIXED, "Antivol et éclairage",
                Line.part("Éclairage avant 50 lux", 1, "29.00"), Line.labor("Pose et branchement", 1, "15.00")),
                today.minusDays(30), PaymentMethod.CB);
        Invoice manonInv = invoice(manon, null, null, today.minusDays(9), today.plusDays(21),
                OperationCategory.MIXED, "Garde-boue et béquille",
                Line.part("Garde-boue (paire)", 1, "24.00"), Line.part("Béquille latérale", 1, "16.00"),
                Line.labor("Pose", 1, "15.00"));
        manonInv.setNotes("Règlement à réception.");
        invoiceRepository.save(manonInv);

        // ── Notes, notifications ─────────────────────────────────
        internalNoteRepository.save(InternalNote.builder()
                .garage(garage).author(owner).entityType(NoteEntityType.CLIENT).entityId(coursiers.getId())
                .important(true)
                .content("Paiement par virement à 30 jours. Un vélo de la flotte doit toujours rester en service : "
                        + "jamais les deux à l'atelier le même jour.")
                .build());
        internalNoteRepository.save(InternalNote.builder()
                .garage(garage).author(hugo).entityType(NoteEntityType.VEHICLE).entityId(bThomas.getId())
                .content("Jeu dans la direction, à resserrer au prochain passage.")
                .build());

        notify(owner, NotificationType.NEW_MESSAGE, "Nouveau message de Léa Martin",
                "« Le feu arrière clignote tout seul aussi. » — RDV révision Moustache Samedi 28.3", false);
        notify(owner, NotificationType.APPOINTMENT_CONFIRMATION, "Nouvelle réservation en ligne",
                "Manon Tessier a réservé « Révision vélo » le "
                        + workday(1).format(DateTimeFormatter.ofPattern("dd/MM")) + " à 09:30. À confirmer.", false);
        notify(owner, NotificationType.QUOTE_ACCEPTED, "Devis accepté",
                "Inès Lambert a signé en ligne le devis " + inesQuote.getQuoteNumber() + ".", false);
        notify(owner, NotificationType.INVOICE_PAID, "Virement reçu",
                "Les Coursiers Nantais ont réglé la facture " + coursiersPaid.getInvoiceNumber() + ".", true);
        notify(owner, NotificationType.QUOTE_SENT, "Devis envoyé",
                "Le devis " + leaQuote.getQuoteNumber() + " a été envoyé à Léa Martin.", true);

        entityManager.flush();
        backdating.forEach(Runnable::run);
        entityManager.clear();

        log.info("  Atelier vélo « {} » ({}) créé : 9 clients, 10 vélos", garage.getName(),
                identity.demo() ? "essai en libre accès" : "démonstration");
        return new Seeded(garage, owner);
    }

    // ── Construction ─────────────────────────────────────────────

    /** Jour ouvré à {@code offset} jours ouvrés d'aujourd'hui (aujourd'hui compris s'il est ouvré). */
    private LocalDate workday(int offset) {
        LocalDate day = today;
        while (day.getDayOfWeek() == DayOfWeek.SUNDAY) day = day.plusDays(1);
        for (int i = 0; i < offset; i++) {
            day = day.plusDays(1);
            while (day.getDayOfWeek() == DayOfWeek.SUNDAY) day = day.plusDays(1);
        }
        return day;
    }

    /** Heure du jour, ramenée à maintenant si elle n'est pas encore passée (chargement matinal). */
    private LocalDateTime earlierToday(int hour, int minute) {
        LocalDateTime at = today.atTime(hour, minute);
        LocalDateTime now = LocalDateTime.now();
        return at.isAfter(now) ? now : at;
    }

    private String nextNumber(String prefix, String period) {
        String key = prefix + "-" + period;
        int value = numberCounters.merge(key, 1, Integer::sum);
        return String.format("%s-%s-%04d", prefix, period, value);
    }

    private GarageService service(String name, ServiceCategory category, String description,
                                  int minutes, String price) {
        GarageService service = GarageService.builder()
                .name(name).category(category).description(description)
                .durationMinutes(minutes).active(true).garage(garage).build();
        service.priceFromTtc(new BigDecimal(price), TVA);
        return garageServiceRepository.save(service);
    }

    private void catalog(String name, String description, String priceHt, String lineType) {
        GarageService item = GarageService.builder()
                .garage(garage).name(name).description(description)
                .lineType(lineType).bookable(false).active(true).build();
        item.priceFromHt(new BigDecimal(priceHt), TVA);
        garageServiceRepository.save(item);
    }

    private void availability(DayOfWeekFlag day, String start, String end, int maxConcurrent) {
        availabilityRepository.save(Availability.builder()
                .dayOfWeek(day).startTime(LocalTime.parse(start)).endTime(LocalTime.parse(end))
                .slotDurationMinutes(30).maxConcurrentAppointments(maxConcurrent)
                .active(true).garage(garage).build());
    }

    private Client client(String firstName, String lastName, String email, String phone,
                          String address, String zip, String city, String notes, User account) {
        LocalDateTime consentDate = LocalDateTime.now().minusMonths(6);
        Client client = Client.builder()
                .firstName(firstName).lastName(lastName).email(email).phone(phone)
                .addressLine1(address).zipCode(zip).city(city).notes(notes)
                .consentGiven(true).consentDate(consentDate)
                .emailTransactionalConsent(true).emailTransactionalConsentDate(consentDate)
                .user(account).build();
        client.getGarages().add(garage);
        return clientRepository.save(client);
    }

    /** Vélo : ni plaque ni kilométrage, identifié par sa marque et son numéro de série. */
    private Vehicle bike(Client owner, String brand, String model, int year, BikeType type, String serialNumber,
                         LocalDate nextService, String notes) {
        return vehicleRepository.save(Vehicle.builder()
                .vehicleType(VehicleType.CYCLE).bikeType(type).serialNumber(serialNumber)
                .brand(brand).model(model).year(year).nextServiceDate(nextService)
                .notes(notes).client(owner).garage(garage).build());
    }

    private Vehicle vehicle(Client owner, String plate, String brand, String model, int year, String fuel,
                            int mileage, LocalDate nextMot, LocalDate nextService, String notes) {
        return vehicleRepository.save(Vehicle.builder()
                .registrationNumber(plate).brand(brand).model(model).year(year)
                .fuelType(fuel).mileage(mileage).nextMotDate(nextMot).nextServiceDate(nextService)
                .notes(notes).client(owner).garage(garage).build());
    }

    private Appointment appointment(Client client, Vehicle vehicle, GarageService service, User mechanic,
                                    LocalDate date, String time, AppointmentStatus status,
                                    String notes, String clientNotes) {
        LocalDateTime start = LocalDateTime.of(date, LocalTime.parse(time));
        return appointmentRepository.save(Appointment.builder()
                .startTime(start).endTime(start.plusMinutes(service.getDurationMinutes()))
                .status(status).notes(notes).clientNotes(clientNotes)
                .garage(garage).client(client).vehicle(vehicle).service(service).mechanic(mechanic)
                .build());
    }

    private void message(Appointment appointment, MessageSender sender, User author, LocalDateTime at, String text) {
        AppointmentMessage message = appointmentMessageRepository.save(AppointmentMessage.builder()
                .appointment(appointment).sender(sender).user(author).message(text)
                .readByClient(sender == MessageSender.CLIENT)
                .readByGarage(sender == MessageSender.GARAGE)
                .build());
        backdating.add(() -> jdbcTemplate.update(
                "UPDATE appointment_messages SET created_at = ? WHERE id = ?", at, message.getId()));
    }

    /**
     * OR dont les lignes et les totaux sont calculés comme dans {@code RepairOrderService}
     * (totaux TTC). Le numéro et les dates suivent le jour d'ouverture ; la dernière modification
     * compte pour « terminé le » et « en attente depuis le » sur la carte « À traiter ».
     */
    private RepairOrder repairOrder(Client client, Vehicle vehicle, User mechanic, RepairOrderStatus status,
                                    String description, LocalDate openedOn, LocalDate lastChangeOn,
                                    Integer mileageIn, Integer mileageOut, Line... lines) {
        RepairOrder order = RepairOrder.builder()
                .orderNumber(nextNumber("OR", openedOn.format(DAY)))
                .status(status).description(description)
                .hourlyRate(hourlyRate)
                .mileageAtEntry(mileageIn).mileageAtExit(mileageOut)
                .garage(garage).client(client).vehicle(vehicle).mechanic(mechanic)
                .build();
        BigDecimal parts = BigDecimal.ZERO;
        BigDecimal labor = BigDecimal.ZERO;
        BigDecimal hours = BigDecimal.ZERO;
        for (Line l : lines) {
            BigDecimal ht = MoneyMath.lineHt(new BigDecimal(l.unitPriceHt()), l.quantity());
            BigDecimal ttc = MoneyMath.lineTtc(ht, TVA);
            order.getLines().add(RepairOrderLine.builder()
                    .description(l.description()).quantity(BigDecimal.valueOf(l.quantity()))
                    .unitPrice(new BigDecimal(l.unitPriceHt())).tvaRate(TVA)
                    .totalHt(ht).totalTtc(ttc).totalPrice(ttc).lineType(l.type())
                    .repairOrder(order).build());
            if ("LABOR".equals(l.type())) {
                labor = labor.add(ttc);
                hours = hours.add(BigDecimal.valueOf(l.quantity()));
            } else {
                parts = parts.add(ttc);
            }
        }
        order.setLaborHours(hours);
        order.setTotalParts(parts);
        order.setTotalLabor(labor);
        order.setTotalAmount(parts.add(labor));
        RepairOrder saved = repairOrderRepository.save(order);
        LocalDateTime created = openedOn.atTime(8, 30);
        LocalDateTime updated = lastChangeOn.equals(today) ? LocalDateTime.now() : lastChangeOn.atTime(17, 30);
        backdating.add(() -> jdbcTemplate.update(
                "UPDATE repair_orders SET created_at = ?, updated_at = ? WHERE id = ?",
                created, updated, saved.getId()));
        return saved;
    }

    private Quote quote(Client client, Vehicle vehicle, QuoteStatus status, LocalDate createdOn,
                        LocalDateTime sentAt, LocalDate validUntil, String notes, Line... lines) {
        Quote quote = Quote.builder()
                .quoteNumber(nextNumber("DEV", createdOn.format(DAY)))
                .status(status).validUntil(validUntil).notes(notes).sentAt(sentAt)
                .garage(garage).client(client).vehicle(vehicle)
                .build();
        BigDecimal totalHt = BigDecimal.ZERO;
        BigDecimal totalTtc = BigDecimal.ZERO;
        for (Line l : lines) {
            BigDecimal ht = MoneyMath.lineHt(new BigDecimal(l.unitPriceHt()), l.quantity());
            BigDecimal ttc = MoneyMath.lineTtc(ht, TVA);
            quote.getLines().add(QuoteLine.builder()
                    .description(l.description()).quantity(BigDecimal.valueOf(l.quantity()))
                    .unitPriceHt(new BigDecimal(l.unitPriceHt())).tvaRate(TVA)
                    .totalHt(ht).totalTtc(ttc).lineType(l.type()).quote(quote).build());
            totalHt = totalHt.add(ht);
            totalTtc = totalTtc.add(ttc);
        }
        quote.setTotalHt(totalHt);
        quote.setTotalTtc(totalTtc);
        quote.setTotalTva(totalTtc.subtract(totalHt));
        Quote saved = quoteRepository.save(quote);
        LocalDateTime created = createdOn.equals(today) ? LocalDateTime.now() : createdOn.atTime(9, 0);
        backdating.add(() -> jdbcTemplate.update(
                "UPDATE quotes SET created_at = ?, updated_at = ? WHERE id = ?", created, created, saved.getId()));
        return saved;
    }

    /** Facture émise depuis un OR : mêmes lignes, en HT, comme le fait la génération depuis la fiche OR. */
    private Invoice invoiceFromOrder(RepairOrder order, LocalDate issuedOn) {
        List<Line> lines = order.getLines().stream()
                .map(l -> new Line(l.getDescription(), l.getQuantity().intValue(), l.getUnitPrice().toPlainString(), l.getLineType()))
                .toList();
        return invoice(order.getClient(), order, null, issuedOn, issuedOn.plusDays(30),
                OperationCategory.MIXED, null, lines.toArray(Line[]::new));
    }

    private Invoice invoice(Client client, RepairOrder order, Quote quote, LocalDate issuedOn, LocalDate dueOn,
                            OperationCategory category, String notes, Line... lines) {
        Invoice invoice = Invoice.builder()
                .invoiceNumber(nextNumber("FA", issuedOn.format(MONTH)))
                .status(InvoiceStatus.ISSUED).type(InvoiceType.INVOICE).operationCategory(category)
                .issueDate(issuedOn).dueDate(dueOn).sentAt(issuedOn.atTime(18, 0)).notes(notes)
                .garage(garage).client(client).repairOrder(order).quote(quote)
                .build();
        BigDecimal totalHt = BigDecimal.ZERO;
        BigDecimal totalTtc = BigDecimal.ZERO;
        for (Line l : lines) {
            BigDecimal ht = MoneyMath.lineHt(new BigDecimal(l.unitPriceHt()), l.quantity());
            BigDecimal ttc = MoneyMath.lineTtc(ht, TVA);
            invoice.getLines().add(InvoiceLine.builder()
                    .description(l.description()).quantity(BigDecimal.valueOf(l.quantity()))
                    .unitPriceHt(new BigDecimal(l.unitPriceHt())).tvaRate(TVA)
                    .totalHt(ht).totalTtc(ttc).invoice(invoice).build());
            totalHt = totalHt.add(ht);
            totalTtc = totalTtc.add(ttc);
        }
        invoice.setTotalHt(totalHt);
        invoice.setTotalTtc(totalTtc);
        invoice.setTotalTva(totalTtc.subtract(totalHt));
        Invoice saved = invoiceRepository.save(invoice);
        LocalDateTime created = issuedOn.atTime(17, 45);
        backdating.add(() -> jdbcTemplate.update(
                "UPDATE invoices SET created_at = ?, updated_at = ? WHERE id = ?", created, created, saved.getId()));
        return saved;
    }

    /** Solde la facture en un règlement, comme « Marquer payée ». */
    private void paid(Invoice invoice, LocalDate on, PaymentMethod method) {
        payment(invoice, invoice.getTotalTtc(), on, method, null);
        invoice.setStatus(InvoiceStatus.PAID);
        invoiceRepository.save(invoice);
    }

    private void payment(Invoice invoice, BigDecimal amount, LocalDate on, PaymentMethod method, String note) {
        invoicePaymentRepository.save(InvoicePayment.builder()
                .invoice(invoice).amount(amount).paymentDate(on).paymentMethod(method).note(note).build());
        BigDecimal paidSoFar = invoice.getDepositAmount() != null ? invoice.getDepositAmount() : BigDecimal.ZERO;
        invoice.setDepositAmount(paidSoFar.add(amount));
        invoice.setPaymentDate(on);
        invoice.setPaymentMethod(method);
    }

    private InspectionReportItem item(InspectionItemCategory category, String label, InspectionItemStatus status,
                                      String notes, int order) {
        return InspectionReportItem.builder()
                .category(category).label(label).status(status).notes(notes).sortOrder(order)
                .includeInQuote(status == InspectionItemStatus.ORANGE || status == InspectionItemStatus.RED)
                .build();
    }

    private void inspection(RepairOrder order, LocalDate on, boolean sentToClient, String notes,
                            InspectionReportItem... items) {
        InspectionReport report = InspectionReport.builder()
                .repairOrder(order).notes(notes)
                .sentAt(sentToClient ? on.atTime(17, 0) : null)
                .build();
        for (InspectionReportItem item : items) {
            item.setReport(report);
            report.getItems().add(item);
        }
        InspectionReport saved = inspectionReportRepository.save(report);
        LocalDateTime created = on.equals(today) ? LocalDateTime.now() : on.atTime(11, 0);
        backdating.add(() -> jdbcTemplate.update(
                "UPDATE inspection_reports SET created_at = ?, updated_at = ? WHERE id = ?",
                created, created, saved.getId()));
    }

    private VehicleReceptionItem receptionItem(String category, String label, ReceptionItemStatus status, String notes) {
        return VehicleReceptionItem.builder().category(category).label(label).status(status).notes(notes).build();
    }

    private void reception(RepairOrder order, LocalDateTime at, Integer mileage, String fuel, String by, String notes,
                           VehicleReceptionItem... items) {
        VehicleReception reception = VehicleReception.builder()
                .garage(garage).vehicle(order.getVehicle()).client(order.getClient()).repairOrder(order)
                .type(ReceptionType.ENTRY).mileage(mileage).fuelLevel(fuel).notes(notes)
                .performedBy(by).performedAt(at)
                .build();
        for (VehicleReceptionItem item : items) {
            item.setReception(reception);
            reception.getItems().add(item);
        }
        VehicleReception saved = vehicleReceptionRepository.save(reception);
        backdating.add(() -> jdbcTemplate.update(
                "UPDATE vehicle_receptions SET created_at = ?, updated_at = ? WHERE id = ?", at, at, saved.getId()));
    }

    private void notify(User user, NotificationType type, String title, String message, boolean read) {
        notificationRepository.save(Notification.builder()
                .type(type).title(title).message(message).read(read).garage(garage).user(user).build());
    }
}
