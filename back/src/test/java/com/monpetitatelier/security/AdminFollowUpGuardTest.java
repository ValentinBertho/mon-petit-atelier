package com.monpetitatelier.security;

import com.monpetitatelier.controller.AdminAccountController;
import com.monpetitatelier.controller.AdminCockpitController;
import com.monpetitatelier.controller.AdminGrowthController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Suivi des ateliers et cockpit : réservés à l'admin plateforme. Aucune route ne redéfinit le
 * contrôle de la classe (un @PreAuthorize de méthode le remplacerait), un gérant reçoit donc 403.
 */
class AdminFollowUpGuardTest {

    @Test
    @DisplayName("Toutes les routes du suivi, du cockpit et de la croissance sont réservées au rôle ADMIN")
    void adminOnly() {
        for (Class<?> controller : new Class<?>[]{AdminAccountController.class, AdminCockpitController.class, AdminGrowthController.class}) {
            PreAuthorize classRule = controller.getAnnotation(PreAuthorize.class);
            assertThat(classRule).as(controller.getSimpleName()).isNotNull();
            assertThat(classRule.value()).isEqualTo("hasRole('ADMIN')");
            for (Method m : controller.getDeclaredMethods()) {
                boolean isRoute = Arrays.stream(m.getAnnotations()).anyMatch(a ->
                        a.annotationType().getPackageName().equals("org.springframework.web.bind.annotation")
                                && a.annotationType().getSimpleName().endsWith("Mapping"));
                if (isRoute) {
                    assertThat(m.getAnnotation(PreAuthorize.class)).as(controller.getSimpleName() + "." + m.getName()).isNull();
                }
            }
        }
    }
}
