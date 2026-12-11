package com.monpetitatelier.service;

import com.monpetitatelier.config.DocumentSequenceSync;
import com.monpetitatelier.config.ShowcaseGarageSeeder;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.repository.DemoTrialRepository;
import com.monpetitatelier.entity.DemoTrial;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.util.DemoSandbox;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ateliers d'essai en libre accès : un visiteur de la landing reçoit sa propre copie de l'atelier
 * de démonstration et y est connecté en gérant, sans inscription.
 *
 * <p>Chaque copie est un atelier à part entière, cloisonné comme les autres. Le drapeau
 * {@code garages.demo} coupe les envois ({@link DemoSandboxGuard}), la réservation publique et
 * l'annuaire ; la copie est supprimée au bout de {@code lifetime-hours} par
 * {@link #deleteExpired()}.
 */
@Slf4j
@Service
public class DemoSandboxService {

    private final ShowcaseGarageSeeder seeder;
    private final DocumentSequenceSync documentSequenceSync;
    private final GarageRepository garageRepository;
    private final GarageForceDeleteService garageForceDeleteService;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final DemoTrialRepository trialRepository;

    @Getter
    private final boolean enabled;
    private final int lifetimeHours;
    private final int maxPerIpPerDay;
    private final long maxActive;

    /** Créations récentes par adresse IP. En mémoire : un redémarrage remet les compteurs à zéro. */
    private final Map<String, Deque<Instant>> creationsByIp = new ConcurrentHashMap<>();

    public DemoSandboxService(ShowcaseGarageSeeder seeder,
                              DocumentSequenceSync documentSequenceSync,
                              GarageRepository garageRepository,
                              GarageForceDeleteService garageForceDeleteService,
                              PasswordEncoder passwordEncoder,
                              JdbcTemplate jdbcTemplate,
                              DemoTrialRepository trialRepository,
                              @Value("${app.demo-sandbox.enabled:false}") boolean enabled,
                              @Value("${app.demo-sandbox.lifetime-hours:24}") int lifetimeHours,
                              @Value("${app.demo-sandbox.max-per-ip-per-day:3}") int maxPerIpPerDay,
                              @Value("${app.demo-sandbox.max-active:200}") long maxActive) {
        this.seeder = seeder;
        this.documentSequenceSync = documentSequenceSync;
        this.garageRepository = garageRepository;
        this.garageForceDeleteService = garageForceDeleteService;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
        this.trialRepository = trialRepository;
        this.enabled = enabled;
        this.lifetimeHours = lifetimeHours;
        this.maxPerIpPerDay = maxPerIpPerDay;
        this.maxActive = maxActive;
    }

    /** Refus de créer un atelier d'essai : fonction coupée, quota de l'adresse IP ou plafond atteint. */
    public static class UnavailableException extends RuntimeException {
        public UnavailableException(String message) {
            super(message);
        }
    }

    /**
     * Crée un atelier d'essai et renvoie son gérant, à qui la session est ouverte.
     *
     * @throws UnavailableException si la fonction est coupée ou qu'une limite est atteinte
     */
    @Transactional
    public User create(String clientIp) {
        return create(clientIp, false);
    }

    /** {@code bike} : copie de l'atelier vélo de démonstration plutôt que du garage auto. */
    @Transactional
    public User create(String clientIp, boolean bike) {
        if (!enabled) {
            throw new UnavailableException("L'essai sans inscription n'est pas ouvert pour le moment.");
        }
        if (garageRepository.countByDemoTrue() >= maxActive) {
            log.warn("[DEMO] Plafond de {} ateliers d'essai atteint", maxActive);
            throw new UnavailableException("Trop d'essais en cours. Réessayez dans quelques heures, "
                    + "ou créez directement votre atelier.");
        }
        if (!reserveForIp(clientIp)) {
            throw new UnavailableException("Vous avez déjà ouvert plusieurs ateliers d'essai aujourd'hui. "
                    + "Reprenez le précédent, ou créez votre atelier.");
        }

        String key = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        ShowcaseGarageSeeder.Identity identity = new ShowcaseGarageSeeder.Identity(
                bike ? "Atelier Rayon Vert" : "Garage des Tilleuls",
                "essai-" + key,
                fakeSiret(),
                "gerant-" + key + "@" + DemoSandbox.EMAIL_DOMAIN,
                "meca-" + key + "@" + DemoSandbox.EMAIL_DOMAIN,
                "cliente-" + key + "@" + DemoSandbox.EMAIL_DOMAIN,
                true,
                LocalDateTime.now().plusHours(lifetimeHours),
                bike);

        // Mot de passe aléatoire jamais communiqué : on n'entre dans un atelier d'essai que par ce bouton.
        String password = passwordEncoder.encode(UUID.randomUUID() + UUID.randomUUID().toString());
        ShowcaseGarageSeeder.Seeded seeded = seeder.seed(password, identity);
        documentSequenceSync.syncAll();
        log.info("[DEMO] Atelier d'essai {} créé, supprimé le {}", seeded.garage().getId(),
                identity.demoExpiresAt());
        // Ligne anonyme qui survit à l'effacement de l'atelier, pour mesurer la conversion des essais.
        trialRepository.save(DemoTrial.builder()
                .trialToken(UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", ""))
                .garageType(bike ? "CYCLE" : "AUTO")
                .garageId(seeded.garage().getId())
                .build());
        return seeded.owner();
    }

    /**
     * Le SIRET est unique en base et exigé pour émettre une facture. Celui d'un atelier d'essai est
     * tiré au hasard sous un préfixe qu'aucun SIREN réel n'utilise (000), avec une clé de Luhn
     * correcte pour passer les contrôles de format.
     */
    static String fakeSiret() {
        StringBuilder digits = new StringBuilder("000");
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        while (digits.length() < 13) {
            digits.append(random.nextInt(10));
        }
        for (int check = 0; check < 10; check++) {
            String candidate = digits.toString() + check;
            if (luhnValid(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Clé de Luhn introuvable");
    }

    private static boolean luhnValid(String number) {
        int sum = 0;
        for (int i = 0; i < number.length(); i++) {
            int digit = number.charAt(number.length() - 1 - i) - '0';
            if (i % 2 == 1) {
                digit *= 2;
                if (digit > 9) digit -= 9;
            }
            sum += digit;
        }
        return sum % 10 == 0;
    }

    private boolean reserveForIp(String clientIp) {
        String ip = clientIp != null ? clientIp : "inconnue";
        Instant now = Instant.now();
        Instant dayAgo = now.minus(Duration.ofDays(1));
        Deque<Instant> created = creationsByIp.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (created) {
            while (!created.isEmpty() && created.peekFirst().isBefore(dayAgo)) {
                created.pollFirst();
            }
            if (created.size() >= maxPerIpPerDay) {
                return false;
            }
            created.addLast(now);
            return true;
        }
    }

    /** Jeton de l'essai d'un atelier, que le navigateur garde pour relier une demande d'atelier. */
    public String trialToken(UUID garageId) {
        if (garageId == null) return null;
        return trialRepository.findByGarageId(garageId).map(DemoTrial::getTrialToken).orElse(null);
    }

    /** L'essai a-t-il servi : au moins une action métier journalisée dans l'atelier d'essai. */
    boolean wasUsed(UUID garageId, LocalDateTime openedAt) {
        Long n = jdbcTemplate.queryForObject(com.monpetitatelier.service.admin.GrowthService.TRIAL_USED_SQL,
                Long.class, garageId, java.sql.Timestamp.valueOf(openedAt));
        return n != null && n > 0;
    }

    private void closeTrial(UUID garageId) {
        try {
            trialRepository.findByGarageId(garageId).ifPresent(trial -> {
                trial.setUsed(wasUsed(garageId, trial.getCreatedAt()));
                trial.setEndedAt(LocalDateTime.now());
                trial.setGarageId(null);
                trialRepository.save(trial);
            });
        } catch (RuntimeException e) {
            log.warn("[DEMO] Bilan de l'essai {} non enregistré : {}", garageId, e.getClass().getSimpleName());
        }
    }

    /** Supprime les ateliers d'essai arrivés à échéance, avec tout ce qu'ils contiennent. */
    public int deleteExpired() {
        creationsByIp.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty()
                        || e.getValue().peekLast().isBefore(Instant.now().minus(Duration.ofDays(1)));
            }
        });

        List<UUID> expired = garageRepository.findExpiredDemoGarageIds(LocalDateTime.now());
        int deleted = 0;
        for (UUID garageId : expired) {
            try {
                closeTrial(garageId);
                // Le journal d'activité d'un atelier d'essai n'a rien à conserver.
                jdbcTemplate.update("DELETE FROM audit_logs WHERE garage_id = ? "
                        + "OR user_id IN (SELECT id FROM users WHERE garage_id = ?)", garageId, garageId);
                garageForceDeleteService.forceDeleteGarage(garageId);
                deleted++;
            } catch (RuntimeException e) {
                log.error("[DEMO] Suppression de l'atelier d'essai {} impossible", garageId, e);
            }
        }
        if (deleted > 0) {
            log.info("[DEMO] {} atelier(s) d'essai supprimé(s)", deleted);
        }
        return deleted;
    }
}
