package com.monpetitatelier.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.servlet.HandlerMapping;

import java.util.regex.Pattern;

/**
 * Route d'une requête sous forme de modèle ({@code /garages/{garageId}/quotes}), sans identifiant
 * réel ni paramètre : c'est ce que le cockpit garde d'une erreur. Repli quand Spring n'a pas
 * trouvé de route : chaque segment qui ressemble à un identifiant devient {@code {id}}.
 */
public final class RouteTemplate {

    private static final int MAX_LENGTH = 200;
    private static final Pattern UUID_SEGMENT =
            Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    private static final Pattern NUMBER_SEGMENT = Pattern.compile("^\\d+$");
    /** Jeton, slug d'essai, plaque… : long et mêlant lettres et chiffres. */
    private static final Pattern TOKEN_SEGMENT = Pattern.compile("^(?=.*\\d)[A-Za-z0-9_\\-.]{16,}$");

    private RouteTemplate() {}

    public static String of(HttpServletRequest request) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (pattern instanceof String p && !p.isBlank() && !p.contains("**")) {
            return truncate(p);
        }
        return fromPath(request.getRequestURI());
    }

    public static String fromPath(String path) {
        if (path == null || path.isBlank()) return "/";
        int query = path.indexOf('?');
        if (query >= 0) path = path.substring(0, query);
        StringBuilder out = new StringBuilder();
        for (String segment : path.split("/")) {
            if (segment.isEmpty()) continue;
            out.append('/');
            boolean looksLikeId = UUID_SEGMENT.matcher(segment).matches()
                    || NUMBER_SEGMENT.matcher(segment).matches()
                    || TOKEN_SEGMENT.matcher(segment).matches();
            out.append(looksLikeId ? "{id}" : segment);
        }
        return truncate(out.length() == 0 ? "/" : out.toString());
    }

    private static String truncate(String s) {
        return s.length() <= MAX_LENGTH ? s : s.substring(0, MAX_LENGTH);
    }
}
