package com.monpetitatelier.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cloisonnement multi-atelier : aucune route scopée par garage n'échappe au garde-fou.
 *
 * <p>Balaie tous les {@code @RestController} du projet et, pour chaque méthode dont l'URL porte un
 * identifiant de garage, exige un {@code @PreAuthorize} — sur la méthode ou sur la classe — qui
 * délègue à {@code garageAccessValidator.hasAccess} <em>en lui passant la variable de chemin de
 * cette route</em>, ou qui réserve la route aux admins plateforme.
 *
 * <p>Le balayage tient là où un test par contrôleur échoue : il couvre les routes qui n'existent
 * pas encore. C'est exactement ainsi que les IDOR corrigés en v0.41 étaient apparus — des méthodes
 * ajoutées au fil de l'eau dans des contrôleurs par ailleurs gardés. La décision d'accès
 * elle-même (garage A contre garage B, propriétaire, mécanicien, client, admin) est éprouvée par
 * {@link GarageAccessValidatorTest}.
 */
class GarageScopedEndpointGuardTest {

    private static final String CONTROLLER_PACKAGE = "com.monpetitatelier.controller";
    private static final Pattern PATH_VARIABLE = Pattern.compile("\\{([^}:]+)");

    /** Contrôleurs entièrement réservés aux admins plateforme : le scoping garage n'y a pas cours. */
    private static final String ADMIN_ONLY = "hasRole('ADMIN')";

    record Endpoint(Class<?> controller, Method method, String path, String scopingVariable) {
        @Override
        public String toString() {
            return controller.getSimpleName() + "#" + method.getName() + " " + path;
        }
    }

    static Stream<Arguments> garageScopedEndpoints() {
        return scanEndpoints().stream().map(Arguments::of);
    }

    @Test
    @DisplayName("Le balayage trouve bien les routes scopées par garage")
    void scanIsNotVacuous() {
        List<Endpoint> endpoints = scanEndpoints();

        assertThat(endpoints)
                .as("aucune route scopée trouvée : le balayage est cassé, pas le code")
                .hasSizeGreaterThan(50);
        assertThat(endpoints).extracting(e -> e.controller().getSimpleName()).contains(
                "QuoteController", "InvoiceController", "RepairOrderController",
                "AppointmentController", "VehicleController", "ClientController");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("garageScopedEndpoints")
    @DisplayName("Chaque route scopée par garage passe par garageAccessValidator")
    void everyGarageScopedEndpointIsGuarded(Endpoint endpoint) {
        String expression = preAuthorizeExpression(endpoint);

        assertThat(expression)
                .as("route scopée par garage sans @PreAuthorize : elle est ouverte à tous les ateliers")
                .isNotNull();

        if (expression.contains(ADMIN_ONLY)) {
            return;
        }

        assertThat(normalize(expression))
                .as("le garde-fou doit recevoir la variable de chemin de cette route (#%s)",
                        endpoint.scopingVariable())
                .contains("@garageAccessValidator.hasAccess(authentication,#" + endpoint.scopingVariable() + ")");
    }

    private static String preAuthorizeExpression(Endpoint endpoint) {
        PreAuthorize onMethod = AnnotatedElementUtils.findMergedAnnotation(endpoint.method(), PreAuthorize.class);
        if (onMethod != null) {
            return onMethod.value();
        }
        PreAuthorize onClass = AnnotationUtils.findAnnotation(endpoint.controller(), PreAuthorize.class);
        return onClass != null ? onClass.value() : null;
    }

    private static String normalize(String expression) {
        return expression.replaceAll("\\s+", "");
    }

    private static List<Endpoint> scanEndpoints() {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));

        List<Endpoint> endpoints = new ArrayList<>();
        for (BeanDefinition definition : scanner.findCandidateComponents(CONTROLLER_PACKAGE)) {
            Class<?> controller = resolve(definition.getBeanClassName());
            String basePath = firstPath(AnnotationUtils.findAnnotation(controller, RequestMapping.class));

            for (Method method : controller.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null) continue;

                String path = basePath + firstPath(mapping);
                scopingVariable(path).ifPresent(variable ->
                        endpoints.add(new Endpoint(controller, method, path, variable)));
            }
        }
        return endpoints;
    }

    /**
     * Variable de chemin qui désigne le garage : {@code garageId} quand il est présent, sinon
     * l'identifiant qui suit directement {@code /garages/} — c'est la forme retenue par
     * {@code GarageController}, où la route {@code /garages/{id}} scope elle aussi un atelier.
     */
    private static java.util.Optional<String> scopingVariable(String path) {
        Matcher matcher = PATH_VARIABLE.matcher(path);
        List<String> variables = new ArrayList<>();
        while (matcher.find()) {
            variables.add(matcher.group(1));
        }
        if (variables.contains("garageId")) {
            return java.util.Optional.of("garageId");
        }
        if (path.startsWith("/garages/{") && !variables.isEmpty()) {
            return java.util.Optional.of(variables.get(0));
        }
        return java.util.Optional.empty();
    }

    private static String firstPath(RequestMapping mapping) {
        if (mapping == null) return "";
        String[] paths = mapping.value().length > 0 ? mapping.value() : mapping.path();
        return paths.length > 0 ? paths[0] : "";
    }

    private static Class<?> resolve(String className) {
        try {
            return Class.forName(className);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Contrôleur introuvable : " + className, e);
        }
    }
}
