import { AdminInboxService } from './core/services/admin-inbox.service';
import { StatusLabelPipe } from './shared/pipes/status-label.pipe';
import { Component, HostListener, inject, OnDestroy, OnInit } from '@angular/core';
import { CommonModule, DOCUMENT } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterOutlet, RouterLink, RouterLinkActive, Router } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { SwUpdate } from '@angular/service-worker';
import { AuthService } from './core/services/auth.service';
import { ModuleService } from './core/services/module.service';
import { NotificationService } from './core/services/notification.service';
import { PushNotificationService } from './core/services/push-notification.service';
import { MechanicService } from './core/services/mechanic.service';
import { ConnectivityService } from './core/services/connectivity.service';
import { InspectionDraftService } from './core/services/inspection-draft.service';
import { BookingStateService } from './public/booking/booking-state.service';
import { ToastService } from './shared/components/toast/toast.service';
import { Notification, notificationLink } from './core/models/notification.model';
import { AuthResponse } from './core/models/user.model';
import { ToastContainerComponent } from './shared/components/toast/toast.component';
import { CookieBannerComponent } from './shared/components/cookie-banner/cookie-banner.component';
import { PwaInstallBannerComponent } from './shared/components/pwa-install-banner/pwa-install-banner.component';
import { ConfirmDialogComponent } from './shared/components/confirm-dialog/confirm-dialog.component';
import { CommandPaletteComponent } from './shared/components/command-palette/command-palette.component';
import { ImpersonationBannerComponent } from './shared/components/impersonation-banner/impersonation-banner.component';
import { NpsPromptComponent } from './shared/components/nps-prompt/nps-prompt.component';
import { DemoBannerComponent } from './shared/components/demo-banner/demo-banner.component';
import { interval, Subscription } from 'rxjs';
import { NavigationEnd } from '@angular/router';
import { filter } from 'rxjs/operators';
import { environment } from '../environments/environment';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterOutlet, RouterLink, RouterLinkActive, ToastContainerComponent, CookieBannerComponent, PwaInstallBannerComponent, ConfirmDialogComponent, CommandPaletteComponent, ImpersonationBannerComponent, DemoBannerComponent, NpsPromptComponent, StatusLabelPipe],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent implements OnInit, OnDestroy {
  private static readonly SIDEBAR_COLLAPSED_KEY = 'mpa.sidebarCollapsed';

  authService = inject(AuthService);
  moduleService = inject(ModuleService);
  adminInbox = inject(AdminInboxService);
  private router = inject(Router);
  private http = inject(HttpClient);
  private swUpdate = inject(SwUpdate);
  private notificationService = inject(NotificationService);
  private pushService = inject(PushNotificationService);
  private mechanicService = inject(MechanicService);
  private connectivityService = inject(ConnectivityService);
  private toastService = inject(ToastService);
  private inspectionDraftService = inject(InspectionDraftService);
  private bookingState = inject(BookingStateService);
  private document = inject(DOCUMENT);

  isOnline$ = this.connectivityService.isOnline$;
  mobileSidebarOpen = false;
  sidebarCollapsed = localStorage.getItem(AppComponent.SIDEBAR_COLLAPSED_KEY) === 'true';
  commandPaletteOpen = false;
  userDropdownOpen = false;
  notificationPanelOpen = false;
  unreadCount = 0;
  recentNotifications: Notification[] = [];

  // Mechanic planning visibility
  hasMechanics = false;

  // Support panel
  supportPanelOpen = false;
  supportSent = false;
  supportSending = false;
  supportForm = { type: 'bug', subject: '', message: '' };

  private pollSub?: Subscription;

  get isLoggedIn(): boolean {
    return this.authService.isLoggedIn();
  }

  /** Atelier vélo : le logo prend des roues de vélo. */
  get isBikeWorkshop(): boolean {
    return this.authService.isBikeWorkshop();
  }

  get isPublicRoute(): boolean {
    return this.router.url.startsWith('/garage/') ||
           this.router.url.startsWith('/mon-espace') ||
           this.router.url.startsWith('/ma-page/imprimer') ||
           this.router.url.startsWith('/settings/encaissements/attestation') ||
           this.router.url.startsWith('/desinscription') ||
           this.router.url.startsWith('/acces-client') ||
           this.router.url.startsWith('/magic-link') ||
           this.router.url === '/login' ||
           this.router.url === '/register';
  }

  get currentUser(): AuthResponse | null {
    return this.authService.getCurrentUser();
  }

  get userInitials(): string {
    const user = this.currentUser;
    if (!user) return '';
    const first = user.firstName?.charAt(0) ?? '';
    const last = user.lastName?.charAt(0) ?? '';
    return (first + last).toUpperCase();
  }

  get isImpersonating(): boolean {
    return this.authService.isImpersonating();
  }

  /** Bandeau fixe en haut (observation ou atelier d'essai) : la mise en page descend d'autant. */
  get hasTopBanner(): boolean {
    return this.isImpersonating || this.authService.isDemo();
  }

  ngOnInit(): void {
    if (this.swUpdate.isEnabled) {
      this.swUpdate.versionUpdates.pipe(
        filter(e => e.type === 'VERSION_READY')
      ).subscribe(() => {
        this.toastService.success('Mise à jour disponible — rechargement dans 3s…');
        setTimeout(() => document.location.reload(), 3000);
      });
    }

    if (this.isLoggedIn) {
      this.loadUnreadCount();
      this.startPolling();
      this.notificationService.connectSse();
      this.loadMechanicCount();
    }

    this.inspectionDraftService.purge();
    this.bookingState.purge();

    this.authService.currentUser$.subscribe(user => {
      if (user) {
        this.loadUnreadCount();
        this.startPolling();
        this.pushService.subscribeIfSupported();
        this.notificationService.connectSse();
        this.loadMechanicCount();
      } else {
        this.unreadCount = 0;
        this.hasMechanics = false;
        this.stopPolling();
        this.notificationService.disconnectSse();
      }
    });

    // React to real-time SSE notifications
    this.notificationService.sseNotification$.subscribe(() => {
      this.loadUnreadCount();
    });

    // Reload mechanic count when leaving settings (user may have added a mechanic)
    this.router.events.pipe(
      filter(e => e instanceof NavigationEnd)
    ).subscribe((e: any) => {
      if (this.currentUser?.role === 'GARAGE_OWNER' && (e.url?.includes('/settings') || e.previousNavigation?.finalUrl?.toString().includes('/settings'))) {
        this.loadMechanicCount();
      }
      this.describePage();
    });
  }

  private describePage(): void {
    const path = this.router.url.split(/[?#]/)[0];
    const garagePage = path.match(/^\/garage\/[^/]+/)?.[0];
    // Sinon toutes les pages se déclareraient copies de l'accueil, et Google n'en garderait qu'une.
    this.document.querySelector('link[rel="canonical"]')?.setAttribute('href', location.origin + (garagePage ?? path));
    this.document.documentElement.classList.toggle('document-scroll', !!garagePage);
  }

  ngOnDestroy(): void {
    this.stopPolling();
    this.notificationService.disconnectSse();
  }

  /**
   * Sur mobile, le bouton « + » de la barre du bas est le seul bouton de création :
   * il crée l'objet de la liste affichée (devis sur Devis, OR sur OR…), un RDV ailleurs.
   */
  get mobileCreateAction(): { link: string; label: string } | null {
    const url = this.router.url.split('?')[0];
    const lists: Record<string, { link: string; label: string }> = {
      '/quotes': { link: '/quotes/new', label: 'Nouveau devis' },
      '/invoices': { link: '/invoices/new', label: 'Nouvelle facture' },
      '/repair-orders': { link: '/repair-orders/new', label: 'Nouvel ordre de réparation' },
      '/clients': { link: '/clients/new', label: 'Nouveau client' },
      '/vehicles': { link: '/vehicles/new', label: this.authService.isBikeWorkshop() ? 'Nouveau vélo' : 'Nouveau véhicule' },
    };
    if (lists[url]) return lists[url];
    return this.moduleService.hasBooking ? { link: '/appointments/new', label: 'Nouveau rendez-vous' } : null;
  }

  toggleMobileSidebar(): void {
    this.mobileSidebarOpen = !this.mobileSidebarOpen;
  }

  closeMobileSidebar(): void {
    this.mobileSidebarOpen = false;
  }

  toggleSidebarCollapse(): void {
    this.sidebarCollapsed = !this.sidebarCollapsed;
    localStorage.setItem(AppComponent.SIDEBAR_COLLAPSED_KEY, String(this.sidebarCollapsed));
  }

  toggleUserDropdown(): void {
    this.userDropdownOpen = !this.userDropdownOpen;
    if (this.userDropdownOpen) this.notificationPanelOpen = false;
  }

  toggleNotificationPanel(): void {
    this.notificationPanelOpen = !this.notificationPanelOpen;
    if (this.userDropdownOpen) this.userDropdownOpen = false;
    if (this.notificationPanelOpen) {
      this.loadRecentNotifications();
    }
  }

  closeNotificationPanel(): void {
    this.notificationPanelOpen = false;
  }

  /** Marque lue et ouvre la fiche concernée quand la notification en a une. */
  openNotification(notification: Notification): void {
    if (!notification.read) {
      this.notificationService.markAsRead(notification.id).subscribe(() => {
        notification.read = true;
        this.unreadCount = Math.max(0, this.unreadCount - 1);
      });
    }
    const link = notificationLink(notification);
    if (link) {
      this.notificationPanelOpen = false;
      this.router.navigate(link);
    }
  }

  markAllAsRead(): void {
    this.notificationService.markAllAsRead().subscribe(() => {
      this.recentNotifications.forEach(n => n.read = true);
      this.unreadCount = 0;
    });
  }

  viewAllNotifications(): void {
    this.notificationPanelOpen = false;
    this.router.navigate(['/notifications']);
  }

  getTypeIcon(type: string): string {
    if (type.startsWith('INVOICE')) return 'Facture';
    if (type.startsWith('REPAIR')) return 'OR';
    if (type.startsWith('QUOTE')) return 'Devis';
    if (type.startsWith('APPOINTMENT')) return 'RDV';
    return 'Info';
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '';
    const date = new Date(dateStr);
    const now = new Date();
    const diffMs = now.getTime() - date.getTime();
    const diffMins = Math.floor(diffMs / 60000);
    const diffHours = Math.floor(diffMins / 60);
    const diffDays = Math.floor(diffHours / 24);
    if (diffMins < 1) return 'À l\'instant';
    if (diffMins < 60) return `${diffMins} min`;
    if (diffHours < 24) return `${diffHours}h`;
    if (diffDays === 1) return 'Hier';
    return date.toLocaleDateString('fr-FR', { day: '2-digit', month: '2-digit' });
  }

  @HostListener('document:keydown', ['$event'])
  onKeyDown(event: KeyboardEvent): void {
    if ((event.metaKey || event.ctrlKey) && event.key === 'k') {
      event.preventDefault();
      if (this.isLoggedIn && !this.isPublicRoute) {
        this.commandPaletteOpen = !this.commandPaletteOpen;
      }
    }
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    const target = event.target as HTMLElement;
    if (!target.closest('.header-user-wrapper')) {
      this.userDropdownOpen = false;
    }
    if (!target.closest('.notification-wrapper')) {
      this.notificationPanelOpen = false;
    }
  }

  logout(): void {
    this.userDropdownOpen = false;
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  openSupportPanel(): void {
    this.supportPanelOpen = true;
    this.supportSent = false;
    this.supportForm = { type: 'bug', subject: '', message: '' };
  }

  closeSupportPanel(): void {
    this.supportPanelOpen = false;
  }

  sendSupport(): void {
    if (!this.supportForm.subject || !this.supportForm.message) return;
    this.supportSending = true;
    // Seuls le type, le sujet, le message et la page (gardée en modèle par le serveur) sont envoyés.
    const body = {
      type: this.supportForm.type,
      subject: this.supportForm.subject,
      message: this.supportForm.message,
      page: this.router.url
    };
    this.http.post(`${environment.apiUrl}/support/contact`, body).subscribe({
      next: () => { this.supportSending = false; this.supportSent = true; },
      error: () => {
        this.supportSending = false;
        this.toastService.error("Message non envoyé. Réessayez dans un instant.");
      }
    });
  }

  private loadUnreadCount(): void {
    if (this.currentUser?.role === 'ADMIN') this.adminInbox.refreshUnread();
    this.notificationService.getUnreadCount().subscribe({
      next: (count) => this.unreadCount = count,
      error: () => this.unreadCount = 0
    });
  }

  private loadRecentNotifications(): void {
    this.notificationService.getUnread().subscribe({
      next: (notifications) => {
        this.recentNotifications = notifications.slice(0, 8);
      },
      error: () => {}
    });
  }

  private startPolling(): void {
    this.stopPolling();
    // Poll every 60 seconds
    this.pollSub = interval(60000).subscribe(() => {
      if (this.isLoggedIn) this.loadUnreadCount();
    });
  }

  private stopPolling(): void {
    this.pollSub?.unsubscribe();
  }

  private loadMechanicCount(): void {
    const user = this.currentUser;
    if (user?.role !== 'GARAGE_OWNER') return;
    const garageId = this.authService.getGarageId();
    if (!garageId) return;
    this.mechanicService.getMechanics(garageId).subscribe({
      next: (list) => this.hasMechanics = list.length > 0,
      error: () => this.hasMechanics = false
    });
  }

  trackById = (i: number, item: any) => item?.id ?? i;
}
