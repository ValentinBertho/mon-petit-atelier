package com.monpetitatelier.security;

import com.monpetitatelier.service.AuditLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;

/**
 * Garde-fou des sessions « voir en tant que ».
 *
 * <p>Un admin qui usurpe un compte peut naviguer et modifier comme l'utilisateur : c'est ce qui
 * permet de reproduire un bug au clic. Mais deux familles d'actions sont irrattrapables et ne
 * doivent jamais partir d'une session de diagnostic :
 *
 * <ul>
 *   <li><strong>Ce qui sort de l'application</strong> — e-mail ou SMS vers un vrai client du garage.
 *       Une fausse manœuvre arrive chez le client et ne se rappelle pas.</li>
 *   <li><strong>Ce qui détruit</strong> — effacement RGPD, suppression forcée de garage, remise à
 *       zéro de la base, changement de mot de passe (qui verrouillerait l'utilisateur hors de son
 *       propre compte).</li>
 * </ul>
 *
 * <p>Tout le reste passe, et <strong>chaque requête non-GET est journalisée</strong> avec l'admin
 * réel comme acteur : une session d'usurpation laisse une trace complète de ce qui a été modifié.
 *
 * <p>{@code /admin/**} est également fermé : la cible n'étant jamais un ADMIN, ces routes
 * échoueraient déjà sur {@code hasRole('ADMIN')}, mais le blocage explicite évite qu'un futur
 * assouplissement des rôles ne rouvre silencieusement un chemin de ré-escalade.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ImpersonationGuardInterceptor implements HandlerInterceptor {

    /**
     * Chemins interdits pendant une usurpation, quelle que soit la méthode HTTP.
     * Les motifs visent des suffixes stables des contrôleurs existants.
     */
    private static final List<String> BLOCKED_PATTERNS = List.of(
            // Ré-escalade vers la console d'administration
            "/admin/**",
            // Envois sortants vers le client : e-mails de documents, messages ad hoc, e-mails de test
            "/**/send-email",
            "/**/message",
            "/**/send-test-email",
            "/**/test-email",
            "/**/send-inspection-report",
            // Destruction et données personnelles
            "/gdpr/**",
            "/**/force-delete",
            "/**/anonymize",
            "/**/client-match/merge",
            // Compte et identité : bloquer, sinon l'admin peut enfermer l'utilisateur hors de chez lui
            "/**/change-password",
            "/**/set-password",
            "/client-portal/profile/change-password"
    );

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private final AuditLogService auditLogService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String actor = (String) request.getAttribute(JwtAuthenticationFilter.IMPERSONATOR_ATTRIBUTE);
        if (actor == null) {
            return true; // session normale : aucun garde-fou
        }

        String path = request.getServletPath();
        String method = request.getMethod();

        if (isBlocked(path)) {
            log.warn("[IMPERSONATION] Action bloquée — admin={} cible={} {} {}",
                    actor, currentSubject(), method, path);
            auditLogService.log(null, actor, "ADMIN:IMPERSONATE_BLOCKED",
                    "Request", null,
                    "Action interdite en usurpation : " + method + " " + path
                            + " (cible " + currentSubject() + ")");
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType("application/json;charset=UTF-8");
            try {
                response.getWriter().write("""
                        {"message":"Action indisponible en mode « voir en tant que ». \
                        Les envois au client et les suppressions sont bloqués pendant une session d'observation. \
                        Revenez à votre compte administrateur pour l'effectuer."}""");
            } catch (Exception ignored) {
                // La réponse 403 suffit ; l'échec d'écriture du corps ne doit pas masquer le blocage.
            }
            return false;
        }

        // Trace de tout ce qui modifie l'état pendant la session.
        if (!"GET".equals(method) && !"HEAD".equals(method) && !"OPTIONS".equals(method)) {
            auditLogService.log(null, actor, "ADMIN:IMPERSONATE_WRITE",
                    "Request", null,
                    method + " " + path + " (cible " + currentSubject() + ")");
        }
        return true;
    }

    private boolean isBlocked(String path) {
        return BLOCKED_PATTERNS.stream().anyMatch(pattern -> MATCHER.match(pattern, path));
    }

    private String currentSubject() {
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : "?";
    }
}
