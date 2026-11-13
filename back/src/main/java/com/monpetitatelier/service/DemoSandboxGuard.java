package com.monpetitatelier.service;

import com.monpetitatelier.util.DemoSandbox;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Décide si un envoi (e-mail, SMS, push) doit être simulé parce qu'il touche un atelier d'essai.
 *
 * <p>Un visiteur peut saisir n'importe quelle adresse dans son atelier d'essai (fiche client,
 * mécanicien, e-mail de l'atelier) : sans ce contrôle, l'atelier d'essai servirait à envoyer des
 * devis ou des liens de connexion à des inconnus depuis notre domaine. Plusieurs portes, parce
 * qu'un envoi ne connaît pas toujours son atelier :
 * <ul>
 *   <li>l'envoi part pendant une requête d'une session d'essai (y compris en tâche de fond) ;</li>
 *   <li>l'atelier de l'envoi est un atelier d'essai ;</li>
 *   <li>le destinataire est dans le domaine réservé aux comptes d'essai ;</li>
 *   <li>le destinataire n'est connu que d'ateliers d'essai (relances planifiées, lien magique
 *       demandé depuis la page de connexion) ;</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class DemoSandboxGuard {

    private final JdbcTemplate jdbcTemplate;

    public boolean isDemoGarage(UUID garageId) {
        if (garageId == null) {
            return false;
        }
        Boolean demo = jdbcTemplate.query("SELECT demo FROM garages WHERE id = ?",
                rs -> rs.next() ? rs.getBoolean(1) : Boolean.FALSE, garageId);
        return Boolean.TRUE.equals(demo);
    }

    public boolean shouldSimulateEmail(UUID garageId, String recipient) {
        return DemoSandbox.isActive()
                || DemoSandbox.isSandboxEmail(recipient)
                || isDemoGarage(garageId)
                || isKnownOnlyToDemoGarages(recipient);
    }

    public boolean shouldSimulate(UUID garageId) {
        return DemoSandbox.isActive() || isDemoGarage(garageId);
    }

    /**
     * Adresse présente dans un atelier d'essai (fiche client, compte, e-mail de l'atelier) et dans
     * aucun vrai atelier : un vrai client d'un vrai atelier continue de recevoir ses e-mails même
     * si un visiteur a recopié son adresse. Un compte d'espace client n'a pas d'atelier : il compte
     * pour les ateliers de ses fiches, et comme vrai compte s'il n'en a aucune (administrateur).
     */
    boolean isKnownOnlyToDemoGarages(String recipient) {
        if (recipient == null || recipient.isBlank()) {
            return false;
        }
        String email = recipient.trim().toLowerCase();
        Boolean onlyDemo = jdbcTemplate.queryForObject("""
                SELECT (
                    EXISTS (SELECT 1 FROM clients c
                            JOIN client_garages cg ON cg.client_id = c.id
                            JOIN garages g ON g.id = cg.garage_id
                            WHERE LOWER(c.email) = ? AND g.demo = true)
                 OR EXISTS (SELECT 1 FROM users u JOIN garages g ON g.id = u.garage_id
                            WHERE LOWER(u.email) = ? AND g.demo = true)
                 OR EXISTS (SELECT 1 FROM garages g WHERE LOWER(g.email) = ? AND g.demo = true)
                ) AND NOT (
                    EXISTS (SELECT 1 FROM clients c
                            JOIN client_garages cg ON cg.client_id = c.id
                            JOIN garages g ON g.id = cg.garage_id
                            WHERE LOWER(c.email) = ? AND g.demo = false)
                 OR EXISTS (SELECT 1 FROM users u JOIN garages g ON g.id = u.garage_id
                            WHERE LOWER(u.email) = ? AND g.demo = false)
                 OR EXISTS (SELECT 1 FROM users u
                            WHERE LOWER(u.email) = ? AND u.garage_id IS NULL
                              AND (EXISTS (SELECT 1 FROM clients c
                                           JOIN client_garages cg ON cg.client_id = c.id
                                           JOIN garages g ON g.id = cg.garage_id
                                           WHERE c.user_id = u.id AND g.demo = false)
                                   OR NOT EXISTS (SELECT 1 FROM clients c WHERE c.user_id = u.id)))
                 OR EXISTS (SELECT 1 FROM garages g WHERE LOWER(g.email) = ? AND g.demo = false)
                )
                """, Boolean.class, email, email, email, email, email, email, email);
        return Boolean.TRUE.equals(onlyDemo);
    }
}
