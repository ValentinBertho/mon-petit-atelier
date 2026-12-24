package com.monpetitatelier.security;

import com.monpetitatelier.controller.AppointmentController;
import com.monpetitatelier.controller.AutomationSettingsController;
import com.monpetitatelier.controller.AvailabilityController;
import com.monpetitatelier.controller.CashJournalController;
import com.monpetitatelier.controller.ClientController;
import com.monpetitatelier.controller.ClientImportController;
import com.monpetitatelier.controller.ClosureDayController;
import com.monpetitatelier.controller.DashboardController;
import com.monpetitatelier.controller.GarageController;
import com.monpetitatelier.controller.GarageActivityController;
import com.monpetitatelier.controller.InvoiceController;
import com.monpetitatelier.controller.MechanicController;
import com.monpetitatelier.controller.RepairOrderTemplateController;
import com.monpetitatelier.controller.WorkshopCatalogController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Routes réservées au propriétaire de l'atelier : un mécanicien n'y a pas accès.
 *
 * <p>{@code GarageAccessValidator.hasAccess} ne regarde que l'atelier. Avant l'audit du
 * 10/11/2026, un mécanicien pouvait donc lire les factures, émettre des avoirs, consulter la caisse,
 * changer les horaires — et créer, désactiver ou supprimer des comptes. Ce test épingle chaque route
 * concernée ; il échoue si l'une perd son contrôle de rôle, ou si une nouvelle route de facturation
 * apparaît sans lui.
 */
class OwnerOnlyEndpointGuardTest {

    private static final String OWNER_ROLE_CHECK = "hasAnyRole('GARAGE_OWNER','ADMIN')";

    private static Stream<Arguments> ownerOnlyHandlers() {
        return Stream.of(
                Arguments.of(MechanicController.class, "addMechanic"),
                Arguments.of(MechanicController.class, "toggleMechanicStatus"),
                Arguments.of(MechanicController.class, "deleteMechanic"),
                Arguments.of(AvailabilityController.class, "createAvailability"),
                Arguments.of(AvailabilityController.class, "updateAvailability"),
                Arguments.of(AvailabilityController.class, "deleteAvailability"),
                Arguments.of(ClosureDayController.class, "createClosureDay"),
                Arguments.of(ClosureDayController.class, "deleteClosureDay"),
                Arguments.of(ClosureDayController.class, "setHolidayOpen"),
                Arguments.of(AutomationSettingsController.class, "update"),
                Arguments.of(RepairOrderTemplateController.class, "create"),
                Arguments.of(RepairOrderTemplateController.class, "update"),
                Arguments.of(RepairOrderTemplateController.class, "delete"),
                Arguments.of(ClientImportController.class, "list"),
                Arguments.of(ClientImportController.class, "preview"),
                Arguments.of(ClientImportController.class, "run"),
                Arguments.of(ClientImportController.class, "cancel"),
                Arguments.of(WorkshopCatalogController.class, "create"),
                Arguments.of(WorkshopCatalogController.class, "update"),
                Arguments.of(WorkshopCatalogController.class, "delete"),
                Arguments.of(DashboardController.class, "getCashClosing"),
                Arguments.of(ClientController.class, "getClientInvoices"),
                Arguments.of(AppointmentController.class, "setBillingWaived"),
                Arguments.of(AppointmentController.class, "mergeClientMatch"),
                Arguments.of(AppointmentController.class, "transferVehicleOfClientMatch"),
                Arguments.of(GarageController.class, "updateGarage"),
                Arguments.of(GarageController.class, "updatePublicPage"),
                Arguments.of(GarageController.class, "addService"),
                Arguments.of(GarageController.class, "updateService"),
                Arguments.of(GarageController.class, "deleteService"),
                Arguments.of(GarageController.class, "completeOnboarding"),
                Arguments.of(GarageController.class, "saveInspectionTemplate"),
                Arguments.of(CashJournalController.class, "overview"),
                Arguments.of(CashJournalController.class, "archive"),
                Arguments.of(GarageActivityController.class, "getActivity"));
    }

    @ParameterizedTest(name = "{0}.{1}")
    @MethodSource("ownerOnlyHandlers")
    @DisplayName("La route est refusée au mécanicien")
    void handlerRequiresOwnerRole(Class<?> controller, String methodName) {
        Method handler = Arrays.stream(controller.getDeclaredMethods())
                .filter(m -> m.getName().equals(methodName))
                .filter(m -> AnnotatedElementUtils.hasAnnotation(m, RequestMapping.class))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        controller.getSimpleName() + "." + methodName + " introuvable : renommée ? Mettre ce test à jour."));

        assertThat(effectiveExpression(controller, handler)).contains(OWNER_ROLE_CHECK);
    }

    @Test
    @DisplayName("Aucune route de facturation n'est ouverte au mécanicien")
    void everyInvoiceHandlerRequiresOwnerRole() {
        List<Method> handlers = Arrays.stream(InvoiceController.class.getDeclaredMethods())
                .filter(m -> AnnotatedElementUtils.hasAnnotation(m, RequestMapping.class))
                .toList();

        assertThat(handlers).isNotEmpty();
        assertThat(handlers).allSatisfy(handler ->
                assertThat(effectiveExpression(InvoiceController.class, handler))
                        .as(handler.getName())
                        .contains(OWNER_ROLE_CHECK));
    }

    /** Une {@code @PreAuthorize} de méthode remplace celle de la classe. */
    private static String effectiveExpression(Class<?> controller, Method handler) {
        PreAuthorize onMethod = handler.getAnnotation(PreAuthorize.class);
        if (onMethod != null) return onMethod.value().replace(" ", "");
        PreAuthorize onClass = controller.getAnnotation(PreAuthorize.class);
        return onClass != null ? onClass.value().replace(" ", "") : "";
    }
}
