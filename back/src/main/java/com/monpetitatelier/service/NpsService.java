package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.NpsResponse;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.NpsResponseRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.service.admin.CockpitScope;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * « Recommanderiez-vous Mon Petit Atelier ? » : proposé au gérant d'un atelier ouvert depuis 30
 * jours, puis tous les 90 jours après une réponse ou un « plus tard ». Jamais dans un atelier
 * d'essai ou de démonstration, ni pendant un « voir en tant que ».
 */
@Service
@RequiredArgsConstructor
public class NpsService {

    static final int FIRST_ASK_DAYS = 30;
    static final int ASK_AGAIN_DAYS = 90;
    static final int COMMENT_MAX = 1000;

    private final NpsResponseRepository repository;
    private final UserRepository userRepository;
    private final CockpitScope scope;

    @Transactional(readOnly = true)
    public boolean shouldAsk(UUID userId, boolean impersonated) {
        if (impersonated) return false;
        User user = userRepository.findById(userId).orElse(null);
        if (!eligibleOwner(user)) return false;
        Garage garage = user.getGarage();
        LocalDateTime now = LocalDateTime.now();
        if (garage.getCreatedAt() == null || garage.getCreatedAt().isAfter(now.minusDays(FIRST_ASK_DAYS))) return false;
        if (scope.excludedGarageIds().contains(garage.getId())) return false;
        return repository.findFirstByUserIdOrderByCreatedAtDesc(userId)
                .map(last -> last.getCreatedAt().isBefore(now.minusDays(ASK_AGAIN_DAYS)))
                .orElse(true);
    }

    @Transactional
    public void answer(UUID userId, boolean impersonated, Integer score, String comment) {
        if (score == null || score < 0 || score > 10) throw new BadRequestException("La note va de 0 à 10");
        String text = comment == null || comment.isBlank() ? null : comment.trim();
        if (text != null && text.length() > COMMENT_MAX) {
            throw new BadRequestException("Commentaire trop long (" + COMMENT_MAX + " caractères au plus)");
        }
        save(userId, impersonated, score, text);
    }

    @Transactional
    public void dismiss(UUID userId, boolean impersonated) {
        save(userId, impersonated, null, null);
    }

    private void save(UUID userId, boolean impersonated, Integer score, String comment) {
        if (impersonated) throw new AccessDeniedException("Pas d'avis pendant un « voir en tant que »");
        User user = userRepository.findById(userId).orElse(null);
        if (!eligibleOwner(user)) throw new AccessDeniedException("Réservé au gérant d'un atelier");
        repository.save(NpsResponse.builder()
                .userId(userId).garageId(user.getGarage().getId()).score(score).comment(comment).build());
    }

    private static boolean eligibleOwner(User user) {
        return user != null && user.getRole() == UserRole.GARAGE_OWNER && user.getGarage() != null
                && !user.getGarage().isDemo();
    }

    // ── Admin ───────────────────────────────────────────────────────────────

    /** Score, répartition et commentaires sur les {@code days} derniers jours. */
    @Transactional(readOnly = true)
    public Map<String, Object> summary(int days) {
        Set<UUID> excluded = scope.excludedGarageIds();
        Map<UUID, String> names = scope.garageNames();
        List<NpsResponse> all = repository.findByCreatedAtAfterOrderByCreatedAtDesc(LocalDateTime.now().minusDays(days))
                .stream().filter(r -> !excluded.contains(r.getGarageId())).toList();
        List<Integer> scores = all.stream().map(NpsResponse::getScore).filter(Objects::nonNull).toList();
        long[] distribution = new long[11];
        scores.forEach(s -> distribution[s]++);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("periodDays", days);
        m.put("responses", scores.size());
        m.put("dismissed", all.size() - scores.size());
        m.put("promoters", scores.stream().filter(s -> s >= 9).count());
        m.put("passives", scores.stream().filter(s -> s == 7 || s == 8).count());
        m.put("detractors", scores.stream().filter(s -> s <= 6).count());
        m.put("score", npsScore(scores));
        m.put("distribution", distribution);
        m.put("comments", all.stream().filter(r -> r.getScore() != null && r.getComment() != null).limit(50)
                .map(r -> {
                    Map<String, Object> c = new LinkedHashMap<>();
                    c.put("score", r.getScore());
                    c.put("comment", r.getComment());
                    c.put("garageId", r.getGarageId());
                    c.put("garageName", names.get(r.getGarageId()));
                    c.put("createdAt", r.getCreatedAt());
                    return c;
                }).toList());
        return m;
    }

    /** Pourcentage de promoteurs (9-10) moins pourcentage de détracteurs (0-6), arrondi. */
    static Integer npsScore(List<Integer> scores) {
        if (scores.isEmpty()) return null;
        long promoters = scores.stream().filter(s -> s >= 9).count();
        long detractors = scores.stream().filter(s -> s <= 6).count();
        return (int) Math.round(100.0 * (promoters - detractors) / scores.size());
    }
}
