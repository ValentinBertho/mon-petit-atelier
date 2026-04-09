import { Component, HostListener, inject, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterOutlet, RouterLink, RouterLinkActive, Router } from '@angular/router';
import { AuthService } from './core/services/auth.service';
import { NotificationService } from './core/services/notification.service';
import { PushNotificationService } from './core/services/push-notification.service';
import { Notification } from './core/models/notification.model';
import { AuthResponse } from './core/models/user.model';
import { ToastContainerComponent } from './shared/components/toast/toast.component';
import { CookieBannerComponent } from './shared/components/cookie-banner/cookie-banner.component';
import { PwaInstallBannerComponent } from './shared/components/pwa-install-banner/pwa-install-banner.component';
import { interval, Subscription } from 'rxjs';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, RouterOutlet, RouterLink, RouterLinkActive, ToastContainerComponent, CookieBannerComponent, PwaInstallBannerComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent implements OnInit, OnDestroy {
  authService = inject(AuthService);
  private router = inject(Router);
  private notificationService = inject(NotificationService);
  private pushService = inject(PushNotificationService);

  mobileSidebarOpen = false;
  userDropdownOpen = false;
  notificationPanelOpen = false;
  unreadCount = 0;
  recentNotifications: Notification[] = [];

  private pollSub?: Subscription;

  get isLoggedIn(): boolean {
    return this.authService.isLoggedIn();
  }

  get isPublicRoute(): boolean {
    return this.router.url.startsWith('/garage/') ||
           this.router.url.startsWith('/mon-espace') ||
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

  ngOnInit(): void {
    if (this.isLoggedIn) {
      this.loadUnreadCount();
      this.startPolling();
      const token = this.authService.getToken();
      if (token) this.notificationService.connectSse(token);
    }

    this.authService.currentUser$.subscribe(user => {
      if (user) {
        this.loadUnreadCount();
        this.startPolling();
        this.pushService.subscribeIfSupported();
        const token = this.authService.getToken();
        if (token) this.notificationService.connectSse(token);
      } else {
        this.unreadCount = 0;
        this.stopPolling();
        this.notificationService.disconnectSse();
      }
    });

    // React to real-time SSE notifications
    this.notificationService.sseNotification$.subscribe(() => {
      this.loadUnreadCount();
    });
  }

  ngOnDestroy(): void {
    this.stopPolling();
    this.notificationService.disconnectSse();
  }

  toggleMobileSidebar(): void {
    this.mobileSidebarOpen = !this.mobileSidebarOpen;
  }

  closeMobileSidebar(): void {
    this.mobileSidebarOpen = false;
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

  markAsRead(notification: Notification): void {
    if (notification.read) return;
    this.notificationService.markAsRead(notification.id).subscribe(() => {
      notification.read = true;
      this.unreadCount = Math.max(0, this.unreadCount - 1);
    });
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
    if (type.startsWith('INVOICE')) return '🧾';
    if (type.startsWith('REPAIR')) return '🔧';
    if (type.startsWith('QUOTE')) return '📋';
    if (type.startsWith('APPOINTMENT')) return '📅';
    return '🔔';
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

  private loadUnreadCount(): void {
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
}
