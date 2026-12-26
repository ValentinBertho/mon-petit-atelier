import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { clientGuard } from './core/guards/client.guard';
import { adminGuard } from './core/guards/admin.guard';
import { garageOwnerGuard } from './core/guards/garage-owner.guard';
import { mechanicGuard } from './core/guards/mechanic.guard';
import { publicOnlyGuard } from './core/guards/public-only.guard';
import { landingGuard } from './core/guards/landing.guard';

export const routes: Routes = [
  { path: '', loadComponent: () => import('./public/landing/landing.component').then(m => m.LandingComponent), canActivate: [landingGuard] },
  { path: 'inscription', loadComponent: () => import('./public/inscription/inscription.component').then(m => m.InscriptionComponent), canActivate: [publicOnlyGuard] },
  { path: 'cgu', loadComponent: () => import('./public/legal/cgu.component').then(m => m.CguComponent) },
  { path: 'demander-atelier', redirectTo: 'inscription', pathMatch: 'full' },
  { path: 'login', loadComponent: () => import('./features/auth/login/login.component').then(m => m.LoginComponent) },
  { path: 'desinscription', loadComponent: () => import('./public/unsubscribe/unsubscribe.component').then(m => m.UnsubscribeComponent) },
  { path: 'magic-link', loadComponent: () => import('./features/auth/magic-link-handler/magic-link-handler.component').then(m => m.MagicLinkHandlerComponent) },
  { path: 'acces-client', loadComponent: () => import('./features/auth/magic-link-handler/magic-link-handler.component').then(m => m.MagicLinkHandlerComponent), data: { request: true } },
  { path: 'register', loadComponent: () => import('./features/auth/register/register.component').then(m => m.RegisterComponent) },
  { path: 'register-mechanic', loadComponent: () => import('./features/auth/register-mechanic/register-mechanic.component').then(m => m.RegisterMechanicComponent) },
  {
    path: 'auth',
    children: [
      { path: 'forgot-password', loadComponent: () => import('./features/auth/forgot-password/forgot-password.component').then(m => m.ForgotPasswordComponent) },
      { path: 'reset-password', loadComponent: () => import('./features/auth/reset-password/reset-password.component').then(m => m.ResetPasswordComponent) },
      { path: 'first-connection', loadComponent: () => import('./features/auth/first-connection/first-connection.component').then(m => m.FirstConnectionComponent) }
    ]
  },
  {
    path: 'onboarding',
    loadComponent: () => import('./features/onboarding/onboarding-wizard.component').then(m => m.OnboardingWizardComponent),
    canActivate: [authGuard]
  },
  {
    path: 'dashboard',
    loadComponent: () => import('./features/dashboard/dashboard.component').then(m => m.DashboardComponent),
    canActivate: [authGuard]
  },
  {
    path: 'jour',
    loadComponent: () => import('./features/dashboard/day-overview/day-overview.component').then(m => m.DayOverviewComponent),
    canActivate: [authGuard]
  },
  {
    path: 'clients',
    canActivate: [authGuard],
    children: [
      { path: '', loadComponent: () => import('./features/clients/client-list/client-list.component').then(m => m.ClientListComponent) },
      { path: 'new', loadComponent: () => import('./features/clients/client-form/client-form.component').then(m => m.ClientFormComponent) },
      { path: 'import', loadComponent: () => import('./features/clients/client-import/client-import.component').then(m => m.ClientImportComponent), canActivate: [garageOwnerGuard] },
      { path: ':id', loadComponent: () => import('./features/clients/client-detail/client-detail.component').then(m => m.ClientDetailComponent) },
      { path: ':id/edit', loadComponent: () => import('./features/clients/client-form/client-form.component').then(m => m.ClientFormComponent) }
    ]
  },
  {
    path: 'vehicles',
    canActivate: [authGuard],
    children: [
      { path: '', loadComponent: () => import('./features/vehicles/vehicle-list/vehicle-list.component').then(m => m.VehicleListComponent) },
      { path: 'new', loadComponent: () => import('./features/vehicles/vehicle-form/vehicle-form.component').then(m => m.VehicleFormComponent) },
      { path: ':id', loadComponent: () => import('./features/vehicles/vehicle-detail/vehicle-detail.component').then(m => m.VehicleDetailComponent) },
      { path: ':id/edit', loadComponent: () => import('./features/vehicles/vehicle-form/vehicle-form.component').then(m => m.VehicleFormComponent) },
      { path: ':id/reception', loadComponent: () => import('./features/vehicles/vehicle-reception/vehicle-reception.component').then(m => m.VehicleReceptionComponent) },
      { path: ':vehicleId/reception/:id', loadComponent: () => import('./features/vehicles/vehicle-reception-detail/vehicle-reception-detail.component').then(m => m.VehicleReceptionDetailComponent) }
    ]
  },
  {
    path: 'appointments',
    canActivate: [authGuard],
    children: [
      { path: '', loadComponent: () => import('./features/appointments/appointment-calendar/appointment-calendar.component').then(m => m.AppointmentCalendarComponent) },
      { path: 'new', loadComponent: () => import('./features/appointments/appointment-new/appointment-new.component').then(m => m.AppointmentNewComponent) },
      { path: 'list', loadComponent: () => import('./features/appointments/appointment-list/appointment-list.component').then(m => m.AppointmentListComponent) },
      { path: ':id', loadComponent: () => import('./features/appointments/appointment-detail/appointment-detail.component').then(m => m.AppointmentDetailComponent) },
      { path: ':id/edit', loadComponent: () => import('./features/appointments/appointment-form/appointment-form.component').then(m => m.AppointmentFormComponent) }
    ]
  },
  {
    path: 'repair-orders',
    canActivate: [authGuard],
    children: [
      { path: '', loadComponent: () => import('./features/repair-orders/repair-order-list/repair-order-list.component').then(m => m.RepairOrderListComponent) },
      { path: 'new', loadComponent: () => import('./features/repair-orders/repair-order-form/repair-order-form.component').then(m => m.RepairOrderFormComponent) },
      { path: ':id', loadComponent: () => import('./features/repair-orders/repair-order-detail/repair-order-detail.component').then(m => m.RepairOrderDetailComponent) },
      { path: ':id/edit', loadComponent: () => import('./features/repair-orders/repair-order-form/repair-order-form.component').then(m => m.RepairOrderFormComponent) },
      { path: ':id/inspection', loadComponent: () => import('./features/repair-orders/inspection-report/inspection-report.component').then(m => m.InspectionReportComponent) }
    ]
  },
  {
    path: 'quotes',
    canActivate: [authGuard],
    children: [
      { path: '', loadComponent: () => import('./features/quotes/quote-list/quote-list.component').then(m => m.QuoteListComponent) },
      { path: 'new', loadComponent: () => import('./features/quotes/quote-form/quote-form.component').then(m => m.QuoteFormComponent) },
      { path: ':id', loadComponent: () => import('./features/quotes/quote-detail/quote-detail.component').then(m => m.QuoteDetailComponent) },
      { path: ':id/edit', loadComponent: () => import('./features/quotes/quote-form/quote-form.component').then(m => m.QuoteFormComponent) }
    ]
  },
  {
    path: 'invoices',
    canActivate: [authGuard, garageOwnerGuard],
    children: [
      { path: '', loadComponent: () => import('./features/invoices/invoice-list/invoice-list.component').then(m => m.InvoiceListComponent) },
      { path: 'new', loadComponent: () => import('./features/invoices/invoice-form/invoice-form.component').then(m => m.InvoiceFormComponent) },
      { path: ':id', loadComponent: () => import('./features/invoices/invoice-detail/invoice-detail.component').then(m => m.InvoiceDetailComponent) }
    ]
  },

  {
    path: 'owner',
    canActivate: [garageOwnerGuard],
    children: [
      { path: 'planning-mecaniciens', loadComponent: () => import('./features/owner/mechanic-planning/mechanic-planning.component').then(m => m.MechanicPlanningComponent) },
      { path: 'demandes-en-attente', loadComponent: () => import('./features/owner/pending-requests/pending-requests.component').then(m => m.PendingRequestsComponent) }
    ]
  },
  {
    path: 'mechanic',
    canActivate: [mechanicGuard],
    children: [
      { path: 'mon-planning', loadComponent: () => import('./features/mechanic/my-schedule/my-schedule.component').then(m => m.MyScheduleComponent) }
    ]
  },

  {
    path: 'admin',
    canActivate: [adminGuard],
    children: [
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
      { path: 'dashboard', loadComponent: () => import('./features/admin/admin-dashboard/admin-dashboard.component').then(m => m.AdminDashboardComponent) },
      { path: 'users', loadComponent: () => import('./features/admin/admin-users/admin-users.component').then(m => m.AdminUsersComponent) },
      { path: 'users/new', loadComponent: () => import('./features/admin/admin-user-form/admin-user-form.component').then(m => m.AdminUserFormComponent) },
      { path: 'users/:id/edit', loadComponent: () => import('./features/admin/admin-user-form/admin-user-form.component').then(m => m.AdminUserFormComponent) },
      { path: 'garages', loadComponent: () => import('./features/admin/admin-garages/admin-garages.component').then(m => m.AdminGaragesComponent) },
      { path: 'garages/:id', loadComponent: () => import('./features/admin/admin-garage-detail/admin-garage-detail.component').then(m => m.AdminGarageDetailComponent) },
      { path: 'workshop-requests', loadComponent: () => import('./features/admin/admin-workshop-requests/admin-workshop-requests.component').then(m => m.AdminWorkshopRequestsComponent) },
      { path: 'logs', loadComponent: () => import('./features/admin/admin-logs/admin-logs.component').then(m => m.AdminLogsComponent) },
      { path: 'messagerie', loadComponent: () => import('./features/admin/admin-inbox/admin-inbox.component').then(m => m.AdminInboxComponent) },
      { path: 'messagerie/:id', loadComponent: () => import('./features/admin/admin-inbox/admin-inbox.component').then(m => m.AdminInboxComponent) },
      { path: 'croissance', loadComponent: () => import('./features/admin/admin-growth/admin-growth.component').then(m => m.AdminGrowthComponent) },
      { path: 'suivi', loadComponent: () => import('./features/admin/admin-follow-up-settings/admin-follow-up-settings.component').then(m => m.AdminFollowUpSettingsComponent) },
      { path: 'retours', loadComponent: () => import('./features/admin/admin-feedback/admin-feedback.component').then(m => m.AdminFeedbackComponent) },
      { path: 'communications', loadComponent: () => import('./features/admin/admin-communications/admin-communications.component').then(m => m.AdminCommunicationsComponent) }
    ]
  },
  {
    path: 'ma-page',
    canActivate: [authGuard, garageOwnerGuard],
    children: [
      {
        path: '',
        canDeactivate: [(page: { confirmLeaving(): boolean | Promise<boolean> }) => page.confirmLeaving()],
        loadComponent: () => import('./features/my-page/my-page.component').then(m => m.MyPageComponent)
      },
      { path: 'imprimer/:what', loadComponent: () => import('./features/my-page/print/page-print.component').then(m => m.PagePrintComponent) }
    ]
  },
  {
    path: 'settings',
    canActivate: [authGuard, garageOwnerGuard],
    children: [
      { path: 'garage', loadComponent: () => import('./features/settings/garage-settings/garage-settings.component').then(m => m.GarageSettingsComponent) },
      { path: 'availabilities', loadComponent: () => import('./features/settings/availability-settings/availability-settings.component').then(m => m.AvailabilitySettingsComponent) },
      { path: 'closure-days', loadComponent: () => import('./features/settings/closure-days/closure-days.component').then(m => m.ClosureDaysComponent) },
      { path: 'mechanics', loadComponent: () => import('./features/settings/mechanic-settings/mechanic-settings.component').then(m => m.MechanicSettingsComponent) },
      { path: 'automations', loadComponent: () => import('./features/settings/automation-settings/automation-settings.component').then(m => m.AutomationSettingsComponent) },
      { path: 'or-templates', loadComponent: () => import('./features/settings/or-template-settings/or-template-settings.component').then(m => m.OrTemplateSettingsComponent) },
      { path: 'encaissements/attestation', loadComponent: () => import('./features/settings/cash-attestation/cash-attestation.component').then(m => m.CashAttestationComponent) },
      { path: 'notifications-log', loadComponent: () => import('./features/settings/notifications-log/notifications-log.component').then(m => m.NotificationsLogComponent) }
    ]
  },
  // Client portal routes
  {
    path: 'mon-espace',
    loadComponent: () => import('./features/client-portal/client-portal-layout/client-portal-layout.component').then(m => m.ClientPortalLayoutComponent),
    canActivate: [clientGuard],
    children: [
      { path: '', loadComponent: () => import('./features/client-portal/portal-dashboard/portal-dashboard.component').then(m => m.PortalDashboardComponent) },
      { path: 'garages', loadComponent: () => import('./features/client-portal/portal-garages/portal-garages.component').then(m => m.PortalGaragesComponent) },
      { path: 'vehicules', loadComponent: () => import('./features/client-portal/portal-vehicles/portal-vehicles.component').then(m => m.PortalVehiclesComponent) },
      { path: 'rendez-vous', loadComponent: () => import('./features/client-portal/portal-appointments/portal-appointments.component').then(m => m.PortalAppointmentsComponent) },
      { path: 'rendez-vous/:id', loadComponent: () => import('./features/client-portal/portal-appointment-detail/portal-appointment-detail.component').then(m => m.PortalAppointmentDetailComponent) },
      { path: 'reparations', loadComponent: () => import('./features/client-portal/portal-repairs/portal-repairs.component').then(m => m.PortalRepairsComponent) },
      { path: 'reparations/:id', loadComponent: () => import('./features/client-portal/portal-repair-order-detail/portal-repair-order-detail.component').then(m => m.PortalRepairOrderDetailComponent) },
      { path: 'devis', loadComponent: () => import('./features/client-portal/portal-quotes/portal-quotes.component').then(m => m.PortalQuotesComponent) },
      { path: 'devis/:id', loadComponent: () => import('./features/client-portal/portal-quote-detail/portal-quote-detail.component').then(m => m.PortalQuoteDetailComponent) },
      { path: 'factures', loadComponent: () => import('./features/client-portal/portal-invoices/portal-invoices.component').then(m => m.PortalInvoicesComponent) },
      { path: 'factures/:id', loadComponent: () => import('./features/client-portal/portal-invoice-detail/portal-invoice-detail.component').then(m => m.PortalInvoiceDetailComponent) },
      { path: 'receptions', loadComponent: () => import('./features/client-portal/portal-receptions/portal-receptions.component').then(m => m.PortalReceptionsComponent) },
      { path: 'receptions/:id', loadComponent: () => import('./features/client-portal/portal-reception-detail/portal-reception-detail.component').then(m => m.PortalReceptionDetailComponent) },
      { path: 'documents', loadComponent: () => import('./features/client-portal/portal-documents/portal-documents.component').then(m => m.PortalDocumentsComponent) },
      { path: 'profil', loadComponent: () => import('./features/client-portal/portal-profile/portal-profile.component').then(m => m.PortalProfileComponent) },
      { path: 'preferences', loadComponent: () => import('./features/client-portal/portal-preferences/portal-preferences.component').then(m => m.PortalPreferencesComponent) }
    ]
  },
  // Public routes (no auth)
  { path: 'garage/:slug', loadComponent: () => import('./public/garage-page/garage-page.component').then(m => m.GaragePageComponent) },
  { path: 'garage/:slug/book', loadComponent: () => import('./public/booking/step-service/step-service.component').then(m => m.StepServiceComponent) },
  { path: 'garage/:slug/book/slot', loadComponent: () => import('./public/booking/step-slot/step-slot.component').then(m => m.StepSlotComponent) },
  { path: 'garage/:slug/book/vehicle', loadComponent: () => import('./public/booking/step-vehicle/step-vehicle.component').then(m => m.StepVehicleComponent) },
  { path: 'garage/:slug/book/client', loadComponent: () => import('./public/booking/step-client/step-client.component').then(m => m.StepClientComponent) },
  { path: 'garage/:slug/book/otp', loadComponent: () => import('./public/booking/step-otp/step-otp.component').then(m => m.StepOtpComponent) },
  { path: 'garage/:slug/book/confirmation', loadComponent: () => import('./public/booking/step-confirmation/step-confirmation.component').then(m => m.StepConfirmationComponent) },
  // Legal pages
  { path: 'legal/privacy-policy', loadComponent: () => import('./public/legal/privacy-policy.component').then(m => m.PrivacyPolicyComponent) },
  { path: 'legal/mentions-legales', loadComponent: () => import('./public/legal/terms.component').then(m => m.TermsComponent) },
  { path: 'legal/terms', loadComponent: () => import('./public/legal/terms.component').then(m => m.TermsComponent) },
  { path: 'legal/dpa', loadComponent: () => import('./public/legal/dpa.component').then(m => m.DpaComponent) },
  {
    path: 'notifications',
    loadComponent: () => import('./features/notifications/notifications.component').then(m => m.NotificationsComponent),
    canActivate: [authGuard]
  },
  { path: '**', loadComponent: () => import('./public/not-found/not-found.component').then(m => m.NotFoundComponent) }
];
